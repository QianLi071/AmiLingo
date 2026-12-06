package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.BenefitDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.PayItemDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.WorkConditionDto;
import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import com.amilingo.platform.module.career.service.CareerVisionClient;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI extraction of offer fields from pasted text, images, PDF or Word files. The AI only reads and labels fields;
 * the result is a draft the user must review before it becomes an offer. Nothing is calculated here.
 */
@Service
public class OfferExtractionService {

    public record ExtractRequest(
            @Size(max = 30000, message = "Pasted text must be at most 30,000 characters.") String text,
            @Size(max = 255, message = "File name is too long.") String fileName,
            @Size(max = 14_000_000, message = "The file must be smaller than about 10 MB.") String fileDataUrl
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Draft(OfferDto offer, Map<String, Double> confidence, List<String> missing, List<String> contractRisks, List<String> notes) {
    }

    public record ExtractionView(String id, String status, Double overallConfidence, String fileName, String kind, Draft draft, String appliedOfferId) {
    }

    private static final Pattern DATA_URL = Pattern.compile("^data:([\\w./+-]+);base64,([A-Za-z0-9+/=\\s]+)$");
    private static final Set<String> DOC_TYPES = Set.of("application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    static final String PROMPT = """
            You extract job offer details for a student comparing offers in Mainland China, Hong Kong and Macao.
            Read only what the material says. Never guess or fill in typical values: leave a field null when it is not stated.
            Never invent tax rates, salaries, benefits, visa outcomes or opinions about the company.
            Write every text field ONLY in English translation, never with the original Chinese next to it: titles, cities,
            labels, evidence and contract risks included (e.g. city "Shanghai", not "上海"). The only exception is the company name,
            which stays exactly as written.

            Return exactly one JSON object:
            {
              "offer": {
                "company": "...", "title": "...", "industry": "...",
                "region": "MAINLAND_CHINA | HONG_KONG | MACAO", "city": "...", "currency": "CNY | HKD | MOP",
                "contractType": "PERMANENT | FIXED_TERM | INTERNSHIP | PART_TIME | UNKNOWN",
                "probationMonths": <int>, "probationPayRate": <0-1, e.g. 0.8 for 80%>, "noticeMonths": <int>,
                "nonCompeteMonths": <int>, "nonCompetePaid": <bool>, "terminationNotes": "...",
                "payItems": [ { "kind": "BASE | GUARANTEED_BONUS | PERFORMANCE_BONUS | COMMISSION | ALLOWANCE | HOUSING | MEAL | SERVICE_CHARGE | TIPS | SIGN_ON | RELOCATION | EQUITY | OTHER",
                               "label": "...", "unit": "MONTHLY | ANNUAL | HOURLY | ONE_TIME | MONTHS_OF_BASE",
                               "guaranteedAmount": <number>, "targetAmount": <number>, "maxAmount": <number>,
                               "monthsPerYear": <number, e.g. 13 for a 13th month or double pay on BASE>,
                               "guaranteed": <bool>, "recurring": <bool>, "taxable": <bool>, "cash": <bool>, "vestingYears": <int>,
                               "evidence": "short quote, translated" } ],
                "benefits": [ { "type": "MEDICAL | HOUSING | MEALS | ACCOMMODATION | TRANSPORT | RETIREMENT_EXTRA | TRAINING | OTHER",
                                "label": "...", "annualValue": <number only if stated>, "evidence": "..." } ],
                "work": { "weeklyHours": <number>, "daysPerWeek": <number>, "schedule": "STANDARD | NINE_NINE_SIX | BIG_SMALL_WEEK | SHIFT | FLEXIBLE",
                          "overtimePaid": <bool>, "overtimeNotes": "...", "nightShift": <bool>, "remoteDaysPerWeek": <number>,
                          "annualLeaveDays": <number> },
                "regionProfile": { "residency": "RESIDENT | NON_RESIDENT", "workPermitType": "NONE | IANG | ASMTP | TTPS | GEP | QMAS | BLUE_CARD | OTHER",
                                   "workPermitStatus": "NOT_REQUIRED | HELD | APPROVED | EMPLOYER_SPONSORING | APPLICATION_PENDING | NOT_STARTED | UNKNOWN",
                                   "permitNotes": "..." }
              },
              "confidence": { "<field path, e.g. company, payItems[0].guaranteedAmount>": <0-1> },
              "missing": [ "important fields the material does not state, e.g. probation length, bonus payout rule" ],
              "contractRisks": [ "clauses worth questioning, quoted and translated, e.g. unpaid non-compete, deposit, fee, penalty for leaving" ]
            }
            Amounts are numbers in the offer currency without symbols or commas. 1万 = 10000, 1k = 1000.
            "13薪"/"double pay" means BASE monthsPerYear 13. A bonus described as a number of months uses unit MONTHS_OF_BASE.
            A Macao blue card that the employer "will apply for" is EMPLOYER_SPONSORING, never APPROVED.
            """;

    private final AiGateway ai;
    private final CareerVisionClient vision;
    private final OfferStore store;
    private final ObjectMapper json;
    private final OfferService offers;

    public OfferExtractionService(AiGateway ai, CareerVisionClient vision, OfferStore store, ObjectMapper json, OfferService offers) {
        this.ai = ai;
        this.vision = vision;
        this.store = store;
        this.json = json;
        this.offers = offers;
    }

    @Transactional
    public ExtractionView extract(String ws, ExtractRequest req) {
        boolean hasText = req.text() != null && !req.text().isBlank();
        boolean hasFile = req.fileDataUrl() != null && !req.fileDataUrl().isBlank();
        if (hasText == hasFile) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Paste the offer text or upload one file.");
        }
        OfferEntities.SourceFile file = new OfferEntities.SourceFile();
        file.setWorkspaceId(ws);
        String raw;
        if (hasText) {
            String text = req.text().trim();
            file.setFileName("Pasted text");
            file.setMimeType("text/plain");
            file.setKind("TEXT");
            file.setSizeBytes((long) text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
            file.setSha256(sha256(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            file.setTextExcerpt(text.length() > 4000 ? text.substring(0, 4000) : text);
            raw = json.writeValueAsString(ai.chatJson(PROMPT, "Offer material:\n\n" + text, Map.class));
        } else {
            Matcher m = DATA_URL.matcher(req.fileDataUrl());
            if (!m.matches()) throw new ApiException(HttpStatus.BAD_REQUEST, "The file could not be read. Upload a PDF, Word document or image.");
            String mime = m.group(1).toLowerCase();
            byte[] bytes = Base64.getMimeDecoder().decode(m.group(2));
            file.setFileName(req.fileName() == null ? "upload" : req.fileName());
            file.setMimeType(mime);
            file.setSizeBytes((long) bytes.length);
            file.setSha256(sha256(bytes));
            if (mime.matches("image/(png|jpeg|webp|gif)")) {
                file.setKind("IMAGE");
                raw = vision.readImages(PROMPT, "Read this offer screenshot and return the JSON object.", List.of(req.fileDataUrl()));
            } else if (DOC_TYPES.contains(mime)) {
                file.setKind(mime.equals("application/pdf") ? "PDF" : "WORD");
                String documentText = vision.readDocumentText(file.getFileName(), bytes);
                String material = documentText.length() > 30_000 ? documentText.substring(0, 30_000) : documentText;
                file.setTextExcerpt(material.length() > 4000 ? material.substring(0, 4000) : material);
                raw = json.writeValueAsString(ai.chatJson(PROMPT, "Offer material:\n\n" + material, Map.class));
            } else {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported file type. Upload a PDF, Word document, PNG, JPEG, WebP or GIF.");
            }
        }
        store.save(file);

        Draft draft = sanitize(parse(raw));
        OfferEntities.AiExtraction x = new OfferEntities.AiExtraction();
        x.setWorkspaceId(ws);
        x.setSourceFileId(file.getId());
        x.setModel(file.getKind().equals("TEXT") ? "shared AiGateway" : "deepseek-flash");
        x.setStatus("PENDING_REVIEW");
        x.setOverallConfidence(overall(draft.confidence()));
        x.setResultJson(json.writeValueAsString(draft));
        store.save(x);
        return view(x, file);
    }

    @Transactional(readOnly = true)
    public List<ExtractionView> list(String ws) {
        return store.byWorkspace(OfferEntities.AiExtraction.class, ws).stream()
                .map(x -> view(x, store.find(OfferEntities.SourceFile.class, x.getSourceFileId()).orElse(null))).toList();
    }

    /** Creates the offer from the user-reviewed fields; the AI draft itself is never used without review. */
    @Transactional
    public OfferDto apply(String ws, String id, OfferDto reviewed) {
        OfferEntities.AiExtraction x = store.owned(OfferEntities.AiExtraction.class, OfferService.parse(id), ws)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Extraction not found."));
        if ("APPLIED".equals(x.getStatus())) throw new ApiException(HttpStatus.BAD_REQUEST, "This extraction was already saved as an offer.");
        OfferDto toSave = new OfferDto(null, reviewed.company(), reviewed.title(), reviewed.industry(), reviewed.region(), reviewed.city(),
                reviewed.currency(), reviewed.contractType(), "AI", "extraction:" + x.getId(),
                reviewed.verificationStatus() == null ? "UNVERIFIED" : reviewed.verificationStatus(), x.getOverallConfidence(),
                reviewed.probationMonths(), reviewed.probationPayRate(), reviewed.noticeMonths(), reviewed.nonCompeteMonths(),
                reviewed.nonCompetePaid(), reviewed.terminationNotes(), reviewed.notes(), reviewed.ratings(), reviewed.payItems(),
                reviewed.benefits(), reviewed.work(), reviewed.regionProfile(), List.of());
        OfferDto created = offers.create(ws, toSave);
        x.setStatus("APPLIED");
        x.setAppliedOfferId(OfferService.parse(created.id()));
        store.merge(x);
        return created;
    }

    // ---------------------------------------------------------------- helpers

    private Draft parse(String raw) {
        try {
            return json.readValue(raw, Draft.class);
        } catch (RuntimeException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI could not read this offer. Please enter it manually.");
        }
    }

    /** Keeps only values the model is allowed to produce; anything outside the allowed lists is dropped. */
    static Draft sanitize(Draft d) {
        OfferDto o = d.offer();
        if (o == null) throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "No offer details were found. Please enter the offer manually.");
        String region = pick(o.region(), "MAINLAND_CHINA", "HONG_KONG", "MACAO");
        String currency = pick(o.currency(), "CNY", "HKD", "MOP");
        if (currency == null && region != null) currency = Map.of("MAINLAND_CHINA", "CNY", "HONG_KONG", "HKD", "MACAO", "MOP").get(region);
        List<PayItemDto> pay = new ArrayList<>();
        for (PayItemDto p : o.payItems() == null ? List.<PayItemDto>of() : o.payItems()) {
            if (p == null) continue;
            String kind = pick(p.kind(), "BASE", "GUARANTEED_BONUS", "PERFORMANCE_BONUS", "COMMISSION", "ALLOWANCE", "HOUSING", "MEAL",
                    "SERVICE_CHARGE", "TIPS", "SIGN_ON", "RELOCATION", "EQUITY", "OTHER");
            String unit = pick(p.unit(), "MONTHLY", "ANNUAL", "HOURLY", "ONE_TIME", "MONTHS_OF_BASE");
            if (kind == null || unit == null) continue;
            pay.add(new PayItemDto(null, kind, text(p.label(), 120), unit, pos(p.guaranteedAmount()), pos(p.targetAmount()), pos(p.maxAmount()),
                    p.monthsPerYear() != null && p.monthsPerYear() >= 1 && p.monthsPerYear() <= 24 ? p.monthsPerYear() : null,
                    p.guaranteed(), p.recurring(), p.taxable(), p.cash(),
                    p.vestingYears() != null && p.vestingYears() >= 1 && p.vestingYears() <= 10 ? p.vestingYears() : null,
                    "AI_EXTRACTED", text(p.evidence(), 1000)));
        }
        List<BenefitDto> benefits = new ArrayList<>();
        for (BenefitDto b : o.benefits() == null ? List.<BenefitDto>of() : o.benefits()) {
            if (b == null) continue;
            String type = pick(b.type(), "MEDICAL", "HOUSING", "MEALS", "ACCOMMODATION", "TRANSPORT", "RETIREMENT_EXTRA", "TRAINING", "OTHER");
            if (type != null) benefits.add(new BenefitDto(null, type, text(b.label(), 120), pos(b.annualValue()), "AI_EXTRACTED", text(b.evidence(), 1000)));
        }
        WorkConditionDto w = o.work();
        WorkConditionDto work = w == null ? null : new WorkConditionDto(range(w.weeklyHours(), 1, 100), range(w.daysPerWeek(), 1, 7),
                pick(w.schedule(), "STANDARD", "NINE_NINE_SIX", "BIG_SMALL_WEEK", "SHIFT", "FLEXIBLE"), w.overtimePaid(), text(w.overtimeNotes(), 500),
                w.nightShift(), range(w.remoteDaysPerWeek(), 0, 7), null, null, range(w.annualLeaveDays(), 0, 60));
        RegionProfileDto r = o.regionProfile();
        RegionProfileDto profile = r == null ? null : new RegionProfileDto(
                "MAINLAND_CHINA".equals(region) ? MainlandCity.of(o.city()) : null, null, null, null, null, null, null, null, null, null,
                pick(r.residency(), "RESIDENT", "NON_RESIDENT"),
                pick(r.workPermitType(), "NONE", "IANG", "ASMTP", "TTPS", "GEP", "QMAS", "BLUE_CARD", "OTHER"),
                pick(r.workPermitStatus(), "NOT_REQUIRED", "HELD", "APPROVED", "EMPLOYER_SPONSORING", "APPLICATION_PENDING", "NOT_STARTED", "UNKNOWN"),
                null, text(r.permitNotes(), 1000));
        OfferDto clean = new OfferDto(null, text(o.company(), 128), text(o.title(), 128), text(o.industry(), 64), region, text(o.city(), 64), currency,
                pick(o.contractType(), "PERMANENT", "FIXED_TERM", "INTERNSHIP", "PART_TIME", "UNKNOWN"), "AI", null, "UNVERIFIED", null,
                o.probationMonths() != null && o.probationMonths() >= 0 && o.probationMonths() <= 24 ? o.probationMonths() : null,
                o.probationPayRate() != null && o.probationPayRate() > 0 && o.probationPayRate() <= 1 ? o.probationPayRate() : null,
                o.noticeMonths() != null && o.noticeMonths() >= 0 ? o.noticeMonths() : null,
                o.nonCompeteMonths() != null && o.nonCompeteMonths() >= 0 ? o.nonCompeteMonths() : null,
                o.nonCompetePaid(), text(o.terminationNotes(), 2000), null, Map.of(), pay, benefits, work, profile, List.of());
        return new Draft(clean, d.confidence() == null ? Map.of() : d.confidence(),
                d.missing() == null ? List.of() : d.missing().stream().filter(s -> s != null && !s.isBlank()).limit(20).toList(),
                d.contractRisks() == null ? List.of() : d.contractRisks().stream().filter(s -> s != null && !s.isBlank()).limit(10).toList(),
                List.of("AI-extracted fields are marked for review. Check every amount against the written offer before saving."));
    }

    /** Mainland city to rule set; unknown cities require the user to enter base limits. */
    static final class MainlandCity {
        static String of(String city) {
            if (city == null) return null;
            String c = city.toLowerCase();
            return c.contains("shanghai") || c.contains("上海") ? "SHANGHAI" : c.contains("beijing") || c.contains("北京") ? "BEIJING" : "CUSTOM";
        }
    }

    private static String pick(String value, String... allowed) {
        if (value == null) return null;
        String v = value.trim().toUpperCase();
        for (String a : allowed) if (a.equals(v)) return a;
        return null;
    }

    private static String text(String value, int limit) {
        if (value == null || value.isBlank()) return null;
        String t = value.trim();
        return t.length() > limit ? t.substring(0, limit) : t;
    }

    private static Double pos(Double v) {
        return v == null || v < 0 ? null : v;
    }

    private static Double range(Double v, double min, double max) {
        return v == null || v < min || v > max ? null : v;
    }

    private static Double overall(Map<String, Double> confidence) {
        return confidence == null || confidence.isEmpty() ? null
                : confidence.values().stream().filter(v -> v != null && v >= 0 && v <= 1).mapToDouble(v -> v).boxed()
                .reduce((a, b) -> a + b).map(sum -> sum / confidence.values().stream().filter(v -> v != null && v >= 0 && v <= 1).count()).orElse(null);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            return null;
        }
    }

    private ExtractionView view(OfferEntities.AiExtraction x, OfferEntities.SourceFile f) {
        Double conf = x.getOverallConfidence() == null || x.getOverallConfidence().isNaN() ? null : x.getOverallConfidence();
        return new ExtractionView(String.valueOf(x.getId()), x.getStatus(), conf, f == null ? null : f.getFileName(), f == null ? null : f.getKind(),
                json.readValue(x.getResultJson(), Draft.class), x.getAppliedOfferId() == null ? null : String.valueOf(x.getAppliedOfferId()));
    }
}

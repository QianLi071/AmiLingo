package com.amilingo.platform.module.career.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.infra.ai.AiGateway;
import com.amilingo.platform.module.career.dto.request.InterviewScreeningRequest;
import com.amilingo.platform.module.career.dto.response.InterviewScreeningView;
import com.amilingo.platform.module.career.dto.response.InterviewScreeningView.Signal;
import com.amilingo.platform.module.career.entity.JobPosting;
import com.amilingo.platform.module.career.enums.JobRegion;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Interview screening based on the career module's own interview-screening skill.
 * Form-field signals are detected in code; the AI adds signals found in pasted text.
 * The verdict is always computed in code from the skill's verdict rules.
 */
@Service
public class InterviewScreeningService {

    static final String SKILL_FILE = "career/skills/interview-screening/SKILL.md";

    static final String DEALBREAKER = "DEALBREAKER";
    static final String MAJOR = "MAJOR";
    static final String WATCH = "WATCH";

    /** Signal catalogue from SKILL.md: id -> {category, severity}. */
    static final Map<String, String[]> CATALOGUE = catalogue();

    private static final BigDecimal SHELL_CAPITAL_LIMIT = new BigDecimal("100000");
    private static final BigDecimal LOW_PAID_IN_RATIO = new BigDecimal("0.25");
    private static final int MANY_LAWSUITS = 5;

    private static final String DISCLAIMER = "This screening is generated from the information you entered and the career module's "
            + "interview-screening rules. It describes warning signs, not legal findings about the company. "
            + "Always verify key facts on Tianyancha or Qichacha and the official job platform.";

    private final AiGateway aiGateway;
    private final JobPostingRepository jobPostingRepository;
    private volatile String skillInstructions;

    public InterviewScreeningService(AiGateway aiGateway, JobPostingRepository jobPostingRepository) {
        this.aiGateway = aiGateway;
        this.jobPostingRepository = jobPostingRepository;
    }

    public InterviewScreeningView screen(InterviewScreeningRequest request) {
        if (nothingProvided(request)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Upload a screenshot or enter at least one detail to check.");
        }
        JobPosting job = resolveJob(request.targetJobId());
        JobRegion region = request.region() != null ? request.region() : job != null ? job.getRegion() : null;
        List<Signal> detected = detectFromFields(request, region);

        String freeText = String.join("\n\u0000\n",
                text(request.hrMessages()), text(request.onlineReviews()), text(request.hrReviews()), text(request.otherNotes()));
        ResumeImprovementService.Masking masking = ResumeImprovementService.mask(freeText);
        String[] masked = masking.text().split("\n\u0000\n", -1);

        String userPrompt = buildUserPrompt(request, job, region, detected, masked);
        InterviewScreeningView raw = aiGateway.chatJson(systemPrompt(), userPrompt, InterviewScreeningView.class);
        if (raw == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The AI service returned no result. Please try again.");
        }
        return finish(raw, detected, masking, request, region);
    }

    // ---------------------------------------------------------------- field rules

    static List<Signal> detectFromFields(InterviewScreeningRequest r, JobRegion region) {
        List<Signal> signals = new ArrayList<>();
        boolean smallTeam = r.headcount() != null && r.headcount() < 20;
        boolean residential = Boolean.TRUE.equals(r.residentialAddress());

        if (smallTeam && residential) {
            signals.add(signal("A5", "Headcount " + r.headcount() + " and a residential address"
                    + (hasText(r.address()) ? " (" + r.address().trim() + ")" : "") + ".",
                    "A very small team operating from a residential flat: no need to look further."));
        }
        if (smallTeam) {
            signals.add(signal("A1", "Headcount: " + r.headcount() + ".",
                    "Teams under 20 are often scam companies, very early start-ups or husband-and-wife businesses."));
        }
        if (residential) {
            signals.add(signal("A2", hasText(r.address()) ? "Address: " + r.address().trim() + "." : "Address is in a residential building.",
                    "A residential office suggests the company has little money; the interview is usually not worth the time."));
        }
        if (Boolean.TRUE.equals(r.logoBlackAndWhite())) {
            signals.add(signal("A3", "Company logo is plain black and white.", "A low-effort brand is a minor sign of a thin operation."));
        }
        if (Boolean.FALSE.equals(r.hasCompanyDescription())) {
            signals.add(signal("A4", "The company profile has no description.", "Without a description you cannot tell what the business actually does."));
        }

        boolean registryApplies = region == null || region == JobRegion.MAINLAND_CHINA;
        if (!registryApplies) {
            return signals;
        }
        BigDecimal registered = r.registeredCapitalCny();
        BigDecimal paidIn = r.paidInCapitalCny();
        if (paidIn != null && (paidIn.signum() == 0
                || (registered != null && registered.signum() > 0
                && paidIn.compareTo(registered.multiply(LOW_PAID_IN_RATIO)) < 0))) {
            signals.add(signal("B1", "Paid-in capital CNY " + plain(paidIn)
                    + (registered != null ? " against registered capital CNY " + plain(registered) : "") + ".",
                    "Little real money has been put into the company; a large registered capital alone means nothing."));
        }
        if (registered != null && registered.compareTo(SHELL_CAPITAL_LIMIT) <= 0) {
            signals.add(signal("B2", "Registered capital CNY " + plain(registered) + ".",
                    "Registered capital of CNY 100,000 or less is typical of shell companies."));
        }
        if (r.insuredEmployees() != null && (r.insuredEmployees() == 0
                || (r.headcount() != null && r.headcount() >= 20 && r.insuredEmployees() * 10 < r.headcount() * 3))) {
            signals.add(signal("B3", r.insuredEmployees() + " insured employees"
                    + (r.headcount() != null ? " for a claimed headcount of " + r.headcount() : "") + ".",
                    "Few insured staff suggests fake hiring or employment without proper contracts."));
        }
        if (r.lawsuitCount() != null && r.lawsuitCount() >= MANY_LAWSUITS) {
            signals.add(signal("B4", r.lawsuitCount() + " lawsuits or legal disputes on record.",
                    "Frequent disputes point to unpaid wages, broken contracts or other legal risk."));
        }
        if (Boolean.TRUE.equals(r.businessAbnormality())) {
            signals.add(signal("B5", "Business abnormality or administrative penalty on record.", "The company has compliance problems."));
        }
        boolean recent = r.foundedDate() != null && r.foundedDate().isAfter(LocalDate.now().minusYears(1));
        if (recent || Boolean.TRUE.equals(r.frequentOwnershipChanges())) {
            List<String> parts = new ArrayList<>();
            if (recent) parts.add("founded on " + r.foundedDate());
            if (Boolean.TRUE.equals(r.frequentOwnershipChanges())) parts.add("frequent changes of legal representative or shareholders");
            signals.add(signal("B6", capitalize(String.join("; ", parts)) + ".", "A short or unstable history deserves extra caution."));
        }
        return signals;
    }

    // ---------------------------------------------------------------- prompt

    String systemPrompt() {
        return loadSkill() + "\n\n" + OUTPUT_CONTRACT;
    }

    private static final String OUTPUT_CONTRACT = """
            ---

            # Web integration notes (added by the AmiLingo career module)

            You are running inside a web app. Signals listed under "Signals already detected from form fields" are confirmed;
            do not repeat them in `signals`. Add only catalogue signals (A1–F4) supported by the free-text input.
            Text such as [EMAIL_1] or [PHONE_1] is a privacy placeholder; keep it unchanged.
            Write everything in English. In `evidence`, give an English translation of any Chinese quote and never the Chinese original;
            the only Chinese allowed anywhere in the output is the company name.

            Return exactly one JSON object and nothing else:
            {
              "verdict": "RISK_DETECTED | NO_RISK_FOUND",
              "headline": "one line",
              "summary": "two to four sentences",
              "signals": [ { "id": "catalogue id, e.g. C2", "evidence": "quoted or paraphrased from the input", "explanation": "why it matters" } ],
              "unknowns": [ "missing check and how to check it" ],
              "hrQuestions": [ "question to ask HR" ],
              "safetyTips": [ "precaution if the student still goes" ]
            }
            """;

    private String buildUserPrompt(InterviewScreeningRequest r, JobPosting job, JobRegion region,
                                   List<Signal> detected, String[] masked) {
        StringBuilder p = new StringBuilder("/interview-screening\n\n## Company\n");
        line(p, "Company name", r.companyName());
        line(p, "Region", region == null ? null : region.name());
        p.append("\n## Company profile\n");
        line(p, "Headcount", r.headcount());
        line(p, "Address", r.address());
        line(p, "Residential building", r.residentialAddress());
        line(p, "Logo is black and white", r.logoBlackAndWhite());
        line(p, "Has a company description", r.hasCompanyDescription());
        line(p, "Company photos", r.companyPhotos());
        p.append("\n## Registry and social insurance\n");
        line(p, "Registered capital (CNY)", r.registeredCapitalCny() == null ? null : plain(r.registeredCapitalCny()));
        line(p, "Paid-in capital (CNY)", r.paidInCapitalCny() == null ? null : plain(r.paidInCapitalCny()));
        line(p, "Insured employees", r.insuredEmployees());
        line(p, "Founded", r.foundedDate());
        line(p, "Lawsuits on record", r.lawsuitCount());
        line(p, "Business abnormality or penalty", r.businessAbnormality());
        line(p, "Frequent ownership changes", r.frequentOwnershipChanges());
        p.append("\n## Job posting\n");
        if (job != null) {
            line(p, "Platform job", job.getCompanyName() + " / " + job.getPositionTitle());
            line(p, "Platform job description", job.getDescription());
            line(p, "Platform job requirements", job.getRequirements());
        }
        line(p, "Job title", r.jobTitle());
        line(p, "Salary", r.salary());
        line(p, "Job description", r.jobDescription());
        p.append("\n## HR messages\n").append(orNone(masked[0]));
        p.append("\n\n## Online reviews (Xiaohongshu / Weibo / Zhihu)\n").append(orNone(masked[1]));
        p.append("\n\n## HR reviews on the job platform\n").append(orNone(masked[2]));
        p.append("\n\n## Other notes\n").append(orNone(masked[3]));
        p.append("\n\n## Signals already detected from form fields\n");
        if (detected.isEmpty()) {
            p.append("(none)\n");
        }
        for (Signal s : detected) {
            p.append("- ").append(s.id()).append(" [").append(s.severity()).append("]: ").append(s.evidence()).append('\n');
        }
        return p.toString();
    }

    private static void line(StringBuilder p, String label, Object value) {
        if (value instanceof String s && !hasText(s)) {
            return;
        }
        if (value != null) {
            p.append("- ").append(label).append(": ").append(value instanceof String s ? s.trim() : value).append('\n');
        }
    }

    private static String orNone(String value) {
        return hasText(value) ? value.trim() : "(not provided)";
    }

    private String loadSkill() {
        String cached = skillInstructions;
        if (cached != null) {
            return cached;
        }
        try (InputStream input = new ClassPathResource(SKILL_FILE).getInputStream()) {
            skillInstructions = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            return skillInstructions;
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Interview screening rules are missing.");
        }
    }

    private JobPosting resolveJob(String targetJobId) {
        if (!hasText(targetJobId)) {
            return null;
        }
        try {
            return jobPostingRepository.findByIdAndActiveTrue(Long.parseLong(targetJobId.trim()))
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The selected job does not exist or is no longer active."));
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid job ID.");
        }
    }

    // ---------------------------------------------------------------- result

    private InterviewScreeningView finish(InterviewScreeningView raw, List<Signal> detected,
                                          ResumeImprovementService.Masking masking,
                                          InterviewScreeningRequest request, JobRegion region) {
        Map<String, Signal> merged = new LinkedHashMap<>();
        detected.forEach(s -> merged.put(s.id(), s));
        boolean registryApplies = region == null || region == JobRegion.MAINLAND_CHINA;
        for (Signal s : list(raw.signals())) {
            if (s == null || s.id() == null) continue;
            String id = s.id().trim().toUpperCase();
            if (!CATALOGUE.containsKey(id) || merged.containsKey(id)) continue;   // only catalogue signals, no duplicates
            if (decidedByFields(id, request)) continue;                          // the form value is authoritative
            if (id.startsWith("B") && !registryApplies) continue;
            if (id.equals("A5")) continue;                                       // A5 is decided from form fields only
            merged.put(id, signal(id, masking.restore(text(s.evidence())), masking.restore(text(s.explanation()))));
        }
        List<Signal> signals = merged.values().stream()
                .sorted((a, b) -> Integer.compare(rank(a.severity()), rank(b.severity())))
                .toList();

        String verdict = verdict(signals);
        boolean aiAgrees = verdict.equals(text(raw.verdict()).toUpperCase());
        return new InterviewScreeningView(
                verdict,
                defaultHeadline(verdict, signals),
                aiAgrees && hasText(raw.summary()) ? masking.restore(raw.summary().trim()) : defaultSummary(verdict, signals),
                signals,
                strings(raw.unknowns(), masking, 6),
                strings(raw.hrQuestions(), masking, 5),
                strings(raw.safetyTips(), masking, 4),
                hasText(request.companyName()) ? request.companyName().trim() : "This company",
                DISCLAIMER);
    }

    /** Signals that the code already decided from a filled-in form field; the AI may not add them. */
    static boolean decidedByFields(String id, InterviewScreeningRequest r) {
        return switch (id) {
            case "A1" -> r.headcount() != null;
            case "A2" -> r.residentialAddress() != null;
            case "A3" -> r.logoBlackAndWhite() != null;
            case "A4" -> r.hasCompanyDescription() != null;
            case "B1" -> r.paidInCapitalCny() != null;
            case "B2" -> r.registeredCapitalCny() != null;
            case "B3" -> r.insuredEmployees() != null;
            case "B4" -> r.lawsuitCount() != null;
            case "B5" -> r.businessAbnormality() != null;
            case "B6" -> r.foundedDate() != null || r.frequentOwnershipChanges() != null;
            default -> false;
        };
    }

    /** SKILL.md verdict: any conflict with any rule, at any severity, means risk. */
    static String verdict(List<Signal> signals) {
        return signals.isEmpty() ? "NO_RISK_FOUND" : "RISK_DETECTED";
    }

    /** Skip the interview outright: a dealbreaker, or three or more major signals. */
    static boolean shouldSkip(List<Signal> signals) {
        long majors = signals.stream().filter(s -> MAJOR.equals(s.severity())).count();
        return signals.stream().anyMatch(s -> DEALBREAKER.equals(s.severity())) || majors >= 3;
    }

    private static String defaultHeadline(String verdict, List<Signal> signals) {
        if (!"RISK_DETECTED".equals(verdict)) {
            return "No conflicts with our rules in what you provided.";
        }
        String count = signals.size() == 1 ? "1 of our rules" : signals.size() + " of our rules";
        return shouldSkip(signals)
                ? "Risk detected: this conflicts with " + count + ". Do not spend time on this interview."
                : "Risk detected: this conflicts with " + count + ". Verify before you go.";
    }

    private static String defaultSummary(String verdict, List<Signal> signals) {
        if (!"RISK_DETECTED".equals(verdict)) {
            return "Nothing you provided breaks any of our rules. This only covers what you entered, so check the items below before you go.";
        }
        return shouldSkip(signals)
                ? "The information you provided breaks our rules in serious ways. Do not spend time on this interview."
                : "The information you provided breaks at least one of our rules. Check each warning sign below before agreeing to an interview.";
    }

    /** True when the student entered nothing at all to judge. */
    static boolean nothingProvided(InterviewScreeningRequest r) {
        return Stream.of(r.companyName(), r.targetJobId(), r.headcount(), r.address(), r.residentialAddress(), r.logoBlackAndWhite(),
                        r.hasCompanyDescription(), r.registeredCapitalCny(), r.paidInCapitalCny(), r.insuredEmployees(), r.foundedDate(),
                        r.lawsuitCount(), r.businessAbnormality(), r.frequentOwnershipChanges(), r.jobTitle(), r.salary(),
                        r.jobDescription(), r.companyPhotos(), r.hrReviews(), r.hrMessages(), r.onlineReviews(), r.otherNotes())
                .allMatch(v -> v == null || (v instanceof String s && s.isBlank()));
    }

    // ---------------------------------------------------------------- helpers

    private static Signal signal(String id, String evidence, String explanation) {
        String[] meta = CATALOGUE.get(id);
        return new Signal(id, meta[0], meta[1], evidence, explanation);
    }

    private static int rank(String severity) {
        return DEALBREAKER.equals(severity) ? 0 : MAJOR.equals(severity) ? 1 : 2;
    }

    private static Map<String, String[]> catalogue() {
        Map<String, String[]> c = new LinkedHashMap<>();
        String profile = "Company profile", registry = "Registry and social insurance", posting = "Job posting",
                photos = "Company photos and reviews", hr = "Communication with HR", reputation = "Online reputation";
        c.put("A1", new String[]{profile, WATCH});
        c.put("A2", new String[]{profile, MAJOR});
        c.put("A3", new String[]{profile, WATCH});
        c.put("A4", new String[]{profile, MAJOR});
        c.put("A5", new String[]{profile, DEALBREAKER});
        c.put("B1", new String[]{registry, MAJOR});
        c.put("B2", new String[]{registry, MAJOR});
        c.put("B3", new String[]{registry, MAJOR});
        c.put("B4", new String[]{registry, MAJOR});
        c.put("B5", new String[]{registry, MAJOR});
        c.put("B6", new String[]{registry, WATCH});
        c.put("C1", new String[]{posting, MAJOR});
        c.put("C2", new String[]{posting, MAJOR});
        c.put("C3", new String[]{posting, MAJOR});
        c.put("C4", new String[]{posting, MAJOR});
        c.put("C5", new String[]{posting, WATCH});
        c.put("C6", new String[]{posting, WATCH});
        c.put("C7", new String[]{posting, WATCH});
        c.put("D1", new String[]{photos, WATCH});
        c.put("D2", new String[]{photos, WATCH});
        c.put("D3", new String[]{photos, WATCH});
        c.put("E1", new String[]{hr, MAJOR});
        c.put("E2", new String[]{hr, MAJOR});
        c.put("E3", new String[]{hr, MAJOR});
        c.put("E4", new String[]{hr, MAJOR});
        c.put("F1", new String[]{reputation, MAJOR});
        c.put("F2", new String[]{reputation, WATCH});
        c.put("F3", new String[]{reputation, MAJOR});
        c.put("F4", new String[]{reputation, MAJOR});
        return Map.copyOf(c);
    }

    private static List<String> strings(List<String> values, ResumeImprovementService.Masking masking, int limit) {
        return list(values).stream().filter(InterviewScreeningService::hasText)
                .map(v -> masking.restore(v.trim())).limit(limit).toList();
    }

    private static <T> List<T> list(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static String plain(BigDecimal value) {
        return String.format("%,.0f", value);
    }

    private static String capitalize(String value) {
        return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

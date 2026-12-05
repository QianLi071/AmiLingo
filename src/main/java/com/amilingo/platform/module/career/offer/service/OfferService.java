package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.entity.JobPosting;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.BenefitDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.PayItemDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.RegionProfileDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.WorkConditionDto;
import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import com.amilingo.platform.module.career.repository.JobPostingRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Offer CRUD, mapping between the unified model and its tables, import from the job library and sample data. */
@Service
public class OfferService {

    public static final int MAX_OFFERS = 20;
    private static final Map<String, String> REGION_CURRENCY = Map.of("MAINLAND_CHINA", "CNY", "HONG_KONG", "HKD", "MACAO", "MOP");

    private final OfferStore store;
    private final ObjectMapper json;
    private final JobPostingRepository jobs;

    public OfferService(OfferStore store, ObjectMapper json, JobPostingRepository jobs) {
        this.store = store;
        this.json = json;
        this.jobs = jobs;
    }

    @Transactional(readOnly = true)
    public List<OfferDto> list(String ws) {
        return store.byWorkspace(OfferEntities.Offer.class, ws).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public OfferDto get(String ws, String id) {
        return toDto(owned(ws, id));
    }

    @Transactional(readOnly = true)
    public List<OfferDto> getAll(String ws, List<String> ids) {
        return ids.stream().map(id -> toDto(owned(ws, id))).toList();
    }

    @Transactional
    public OfferDto create(String ws, OfferDto dto) {
        if (store.byWorkspace(OfferEntities.Offer.class, ws).size() >= MAX_OFFERS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can keep up to " + MAX_OFFERS + " offers. Delete one first.");
        }
        OfferEntities.Offer offer = new OfferEntities.Offer();
        offer.setWorkspaceId(ws);
        apply(offer, dto);
        store.save(offer);
        saveChildren(offer.getId(), dto);
        return toDto(offer);
    }

    @Transactional
    public OfferDto update(String ws, String id, OfferDto dto) {
        OfferEntities.Offer offer = owned(ws, id);
        apply(offer, dto);
        store.merge(offer);
        clearChildren(offer.getId());
        saveChildren(offer.getId(), dto);
        return toDto(offer);
    }

    @Transactional
    public void delete(String ws, String id) {
        OfferEntities.Offer offer = owned(ws, id);
        clearChildren(offer.getId());
        store.remove(offer);
    }

    /** Pre-fills an offer from the job library. Pay is left empty: the job posting is not the offer. */
    @Transactional
    public OfferDto importJob(String ws, String jobId) {
        JobPosting job = jobs.findByIdAndActiveTrue(parse(jobId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The job does not exist or is no longer active."));
        String region = job.getRegion().name();
        OfferDto dto = new OfferDto(null, job.getCompanyName(), job.getPositionTitle(), job.getIndustry(), region, job.getLocation(),
                REGION_CURRENCY.get(region), "UNKNOWN", "JOB", "job:" + job.getId(), "UNVERIFIED", null,
                null, null, null, null, null, null, "Imported from the AmiLingo job library. Add the pay and terms from your written offer.",
                Map.of(), List.of(), List.of(), null, null, List.of());
        return create(ws, dto);
    }

    /** Three illustrative offers (Shanghai, Hong Kong, Macao). Clearly labelled as sample data. */
    @Transactional
    public List<OfferDto> loadSamples(String ws) {
        try (InputStream in = new ClassPathResource("career/offer-rules/sample-offers.json").getInputStream()) {
            List<OfferDto> samples = json.readValue(in, new TypeReference<>() {});
            List<OfferDto> created = new ArrayList<>();
            for (OfferDto s : samples) created.add(create(ws, s));
            return created;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Sample offers are missing.");
        }
    }

    // ---------------------------------------------------------------- mapping

    private OfferEntities.Offer owned(String ws, String id) {
        return store.owned(OfferEntities.Offer.class, parse(id), ws)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found."));
    }

    static Long parse(String id) {
        try {
            return Long.parseLong(id);
        } catch (RuntimeException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid id.");
        }
    }

    private void apply(OfferEntities.Offer o, OfferDto d) {
        o.setCompany(d.company().trim());
        o.setTitle(d.title().trim());
        o.setIndustry(d.industry());
        o.setRegion(d.region());
        o.setCity(d.city());
        o.setCurrency(d.currency());
        o.setContractType(d.contractType());
        o.setSource(d.source() == null ? "MANUAL" : d.source());
        o.setSourceRef(d.sourceRef());
        o.setVerificationStatus(d.verificationStatus() == null ? "UNVERIFIED" : d.verificationStatus());
        o.setAiConfidence(d.aiConfidence());
        o.setProbationMonths(d.probationMonths());
        o.setProbationPayRate(d.probationPayRate());
        o.setNoticeMonths(d.noticeMonths());
        o.setNonCompeteMonths(d.nonCompeteMonths());
        o.setNonCompetePaid(d.nonCompetePaid());
        o.setTerminationNotes(d.terminationNotes());
        o.setNotes(d.notes());
        o.setRatingsJson(json.writeValueAsString(d.ratings() == null ? Map.of() : clampRatings(d.ratings())));
        o.setMissingJson(json.writeValueAsString(missingFields(d)));
    }

    private static Map<String, Integer> clampRatings(Map<String, Integer> ratings) {
        Map<String, Integer> clean = new java.util.LinkedHashMap<>();
        Set<String> allowed = Set.of("GROWTH", "BRAND", "INDUSTRY", "FAMILY", "ROLE_FIT");
        ratings.forEach((k, v) -> {
            if (allowed.contains(k) && v != null) clean.put(k, Math.max(1, Math.min(5, v)));
        });
        return clean;
    }

    /** Fields the comparison needs and the user has not provided; stored so lists can show "to confirm". */
    static List<String> missingFields(OfferDto d) {
        Set<String> missing = new LinkedHashSet<>();
        List<PayItemDto> pay = d.payItems() == null ? List.of() : d.payItems();
        PayItemDto base = pay.stream().filter(p -> "BASE".equals(p.kind())).findFirst().orElse(null);
        if (base == null || base.guaranteedAmount() == null && base.targetAmount() == null) missing.add("Base salary");
        if (base != null && base.monthsPerYear() == null && "MONTHLY".equals(base.unit())) missing.add("Salary months per year");
        pay.stream().filter(p -> !"BASE".equals(p.kind()) && p.guaranteedAmount() == null && p.targetAmount() == null && p.maxAmount() == null)
                .forEach(p -> missing.add((p.label() == null ? p.kind() : p.label()) + " amount"));
        WorkConditionDto w = d.work();
        if (w == null || w.weeklyHours() == null && !"NINE_NINE_SIX".equals(w.schedule())) missing.add("Weekly hours");
        if (w == null || w.annualLeaveDays() == null) missing.add("Annual leave");
        if (w == null || w.commuteMinutesOneWay() == null) missing.add("Commute time");
        if (d.probationMonths() == null) missing.add("Probation length");
        if (d.contractType() == null || "UNKNOWN".equals(d.contractType())) missing.add("Contract type");
        RegionProfileDto r = d.regionProfile();
        if (r == null || r.workPermitStatus() == null || "UNKNOWN".equals(r.workPermitStatus())) missing.add("Work permit status");
        if ("MACAO".equals(d.region()) && (r == null || r.residency() == null)) missing.add("Macao residency");
        if ("MAINLAND_CHINA".equals(d.region()) && (r == null || r.ruleCity() == null)) missing.add("Social insurance city");
        if (d.benefits() != null) {
            d.benefits().stream().filter(b -> b.annualValue() == null).forEach(b -> missing.add((b.label() == null ? b.type() : b.label()) + " value"));
        }
        return List.copyOf(missing);
    }

    private void clearChildren(Long offerId) {
        store.deleteByOffer(OfferEntities.PayItem.class, offerId);
        store.deleteByOffer(OfferEntities.Benefit.class, offerId);
        store.deleteByOffer(OfferEntities.WorkCondition.class, offerId);
        store.deleteByOffer(OfferEntities.RegionProfile.class, offerId);
    }

    private void saveChildren(Long offerId, OfferDto d) {
        int i = 0;
        for (PayItemDto p : d.payItems() == null ? List.<PayItemDto>of() : d.payItems()) {
            OfferEntities.PayItem e = new OfferEntities.PayItem();
            e.setOfferId(offerId); e.setPosition(i++); e.setKind(p.kind()); e.setLabel(p.label()); e.setUnit(p.unit());
            e.setGuaranteedAmount(p.guaranteedAmount()); e.setTargetAmount(p.targetAmount()); e.setMaxAmount(p.maxAmount());
            e.setMonthsPerYear(p.monthsPerYear()); e.setGuaranteed(p.guaranteed()); e.setRecurring(p.recurring());
            e.setTaxable(p.taxable()); e.setCash(p.cash()); e.setVestingYears(p.vestingYears());
            e.setStatus(p.status() == null ? "CONFIRMED" : p.status()); e.setEvidence(p.evidence());
            store.save(e);
        }
        i = 0;
        for (BenefitDto b : d.benefits() == null ? List.<BenefitDto>of() : d.benefits()) {
            OfferEntities.Benefit e = new OfferEntities.Benefit();
            e.setOfferId(offerId); e.setPosition(i++); e.setType(b.type()); e.setLabel(b.label()); e.setAnnualValue(b.annualValue());
            e.setStatus(b.status() == null ? "CONFIRMED" : b.status()); e.setEvidence(b.evidence());
            store.save(e);
        }
        if (d.work() != null) {
            WorkConditionDto w = d.work();
            OfferEntities.WorkCondition e = new OfferEntities.WorkCondition();
            e.setOfferId(offerId); e.setWeeklyHours(w.weeklyHours()); e.setDaysPerWeek(w.daysPerWeek()); e.setSchedule(w.schedule());
            e.setOvertimePaid(w.overtimePaid()); e.setOvertimeNotes(w.overtimeNotes()); e.setNightShift(w.nightShift());
            e.setRemoteDaysPerWeek(w.remoteDaysPerWeek()); e.setCommuteMinutesOneWay(w.commuteMinutesOneWay());
            e.setCrossBorder(w.crossBorder()); e.setAnnualLeaveDays(w.annualLeaveDays());
            store.save(e);
        }
        if (d.regionProfile() != null) {
            RegionProfileDto r = d.regionProfile();
            OfferEntities.RegionProfile e = new OfferEntities.RegionProfile();
            e.setOfferId(offerId); e.setRuleCity(r.ruleCity()); e.setCustomBaseMin(r.customBaseMin()); e.setCustomBaseMax(r.customBaseMax());
            e.setCustomHousingFundMin(r.customHousingFundMin()); e.setCustomHousingFundMax(r.customHousingFundMax());
            e.setSocialBaseOverride(r.socialBaseOverride()); e.setHousingFundRate(r.housingFundRate());
            e.setSpecialDeductionsAnnual(r.specialDeductionsAnnual()); e.setHkAllowances(r.hkAllowances()); e.setHkOtherDeductions(r.hkOtherDeductions());
            e.setResidency(r.residency()); e.setWorkPermitType(r.workPermitType()); e.setWorkPermitStatus(r.workPermitStatus());
            e.setEmployerQuotaConfirmed(r.employerQuotaConfirmed()); e.setPermitNotes(r.permitNotes());
            store.save(e);
        }
    }

    OfferDto toDto(OfferEntities.Offer o) {
        List<PayItemDto> pay = store.byOffer(OfferEntities.PayItem.class, o.getId()).stream()
                .map(e -> new PayItemDto(String.valueOf(e.getId()), e.getKind(), e.getLabel(), e.getUnit(), e.getGuaranteedAmount(),
                        e.getTargetAmount(), e.getMaxAmount(), e.getMonthsPerYear(), e.getGuaranteed(), e.getRecurring(), e.getTaxable(),
                        e.getCash(), e.getVestingYears(), e.getStatus(), e.getEvidence())).toList();
        List<BenefitDto> benefits = store.byOffer(OfferEntities.Benefit.class, o.getId()).stream()
                .map(e -> new BenefitDto(String.valueOf(e.getId()), e.getType(), e.getLabel(), e.getAnnualValue(), e.getStatus(), e.getEvidence())).toList();
        WorkConditionDto work = store.byOffer(OfferEntities.WorkCondition.class, o.getId()).stream().findFirst()
                .map(e -> new WorkConditionDto(e.getWeeklyHours(), e.getDaysPerWeek(), e.getSchedule(), e.getOvertimePaid(), e.getOvertimeNotes(),
                        e.getNightShift(), e.getRemoteDaysPerWeek(), e.getCommuteMinutesOneWay(), e.getCrossBorder(), e.getAnnualLeaveDays())).orElse(null);
        RegionProfileDto profile = store.byOffer(OfferEntities.RegionProfile.class, o.getId()).stream().findFirst()
                .map(e -> new RegionProfileDto(e.getRuleCity(), e.getCustomBaseMin(), e.getCustomBaseMax(), e.getCustomHousingFundMin(),
                        e.getCustomHousingFundMax(), e.getSocialBaseOverride(), e.getHousingFundRate(), e.getSpecialDeductionsAnnual(),
                        e.getHkAllowances(), e.getHkOtherDeductions(), e.getResidency(), e.getWorkPermitType(), e.getWorkPermitStatus(),
                        e.getEmployerQuotaConfirmed(), e.getPermitNotes())).orElse(null);
        return new OfferDto(String.valueOf(o.getId()), o.getCompany(), o.getTitle(), o.getIndustry(), o.getRegion(), o.getCity(), o.getCurrency(),
                o.getContractType(), o.getSource(), o.getSourceRef(), o.getVerificationStatus(), o.getAiConfidence(), o.getProbationMonths(),
                o.getProbationPayRate(), o.getNoticeMonths(), o.getNonCompeteMonths(), o.getNonCompetePaid(), o.getTerminationNotes(), o.getNotes(),
                readMap(o.getRatingsJson()), pay, benefits, work, profile, readList(o.getMissingJson()));
    }

    private Map<String, Integer> readMap(String value) {
        return value == null ? Map.of() : json.readValue(value, new TypeReference<Map<String, Integer>>() {});
    }

    private List<String> readList(String value) {
        return value == null ? List.of() : json.readValue(value, new TypeReference<List<String>>() {});
    }
}

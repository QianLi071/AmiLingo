package com.amilingo.platform.module.career.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

/**
 * Facts read from screenshots for the interview check. Every field is optional: null means it was not visible.
 * Field names match {@code InterviewScreeningRequest} so the page can fill its form directly.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ScreeningExtractionView(
        String companyName,
        String region,
        Integer headcount,
        String address,
        Boolean residentialAddress,
        Boolean logoBlackAndWhite,
        Boolean hasCompanyDescription,
        BigDecimal registeredCapitalCny,
        BigDecimal paidInCapitalCny,
        Integer insuredEmployees,
        String foundedDate,
        Integer lawsuitCount,
        Boolean businessAbnormality,
        Boolean frequentOwnershipChanges,
        String jobTitle,
        String salary,
        String jobDescription,
        String companyPhotos,
        String hrReviews,
        String hrMessages,
        String onlineReviews,
        String otherNotes,
        List<ImageNote> images
) {

    /** What each screenshot was and whether it could be read. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ImageNote(Integer index, String kind, Boolean readable, String note) {
    }
}

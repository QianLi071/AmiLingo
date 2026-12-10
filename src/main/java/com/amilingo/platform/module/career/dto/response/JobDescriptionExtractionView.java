package com.amilingo.platform.module.career.dto.response;

/** Job details read from screenshots. All visible text is returned in English. */
public record JobDescriptionExtractionView(
        String companyName,
        String jobTitle,
        String jobDescription
) {
}

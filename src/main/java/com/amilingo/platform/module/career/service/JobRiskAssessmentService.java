package com.amilingo.platform.module.career.service;

import com.amilingo.platform.module.career.dto.request.JobRiskAssessmentRequest;
import com.amilingo.platform.module.career.dto.response.JobRiskAssessmentView;
import com.amilingo.platform.module.career.dto.response.JobRiskAssessmentView.RiskSignalView;
import com.amilingo.platform.module.career.enums.RiskLevel;
import com.amilingo.platform.module.career.enums.RiskSeverity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class JobRiskAssessmentService {

    private static final String DISCLAIMER =
            "This result organises points that require verification. It is not a final judgement about an employer's credit, legality, or whether you should apply.";

    public JobRiskAssessmentView assess(JobRiskAssessmentRequest request) {
        List<WeightedSignal> weightedSignals = new ArrayList<>();
        evaluateCriticalConduct(request, weightedSignals);
        evaluateRecruitingTransparency(request, weightedSignals);
        evaluateCompanyContext(request, weightedSignals);

        int score = Math.min(100, weightedSignals.stream().mapToInt(WeightedSignal::weight).sum());
        boolean critical = weightedSignals.stream()
                .anyMatch(signal -> signal.view().severity() == RiskSeverity.CRITICAL);
        RiskLevel level = critical || score >= 50
                ? RiskLevel.HIGH
                : score >= 25 ? RiskLevel.MEDIUM : RiskLevel.LOW;

        return new JobRiskAssessmentView(
                request.companyName().trim(),
                score,
                level,
                weightedSignals.stream().map(WeightedSignal::view).toList(),
                buildChecklist(request),
                DISCLAIMER
        );
    }

    private void evaluateCriticalConduct(JobRiskAssessmentRequest request, List<WeightedSignal> signals) {
        if (Boolean.TRUE.equals(request.chargesApplicantFees())) {
            add(signals, 40, "APPLICANT_FEE", RiskSeverity.CRITICAL,
                    "Applicant fee requested", "Legitimate recruitment normally does not require applicants to pay training fees, deposits, or guarantees in advance.");
        }
        if (Boolean.TRUE.equals(request.requestsSensitiveDataBeforeOffer())) {
            add(signals, 30, "EARLY_SENSITIVE_DATA", RiskSeverity.HIGH,
                    "Sensitive data requested too early", "A request for bank details, verification codes, or original identity documents before a formal offer requires immediate verification of the purpose and recipient.");
        }
    }

    private void evaluateRecruitingTransparency(JobRiskAssessmentRequest request, List<WeightedSignal> signals) {
        if (Boolean.FALSE.equals(request.verifiedBusinessAddress())) {
            add(signals, 12, "UNVERIFIED_ADDRESS", RiskSeverity.MEDIUM,
                    "Business address not verified", "Cross-check the workplace using company registration records, maps, and the interview invitation.");
        }
        if (Boolean.FALSE.equals(request.officialWebsite())) {
            add(signals, 8, "NO_OFFICIAL_WEBSITE", RiskSeverity.LOW,
                    "No official website found", "The absence of a website does not prove that an employer is unreliable, but additional checks through registration records and public sources are needed.");
        }
        if (Boolean.TRUE.equals(request.usesOnlyPersonalMessaging())) {
            add(signals, 12, "PERSONAL_CONTACT_ONLY", RiskSeverity.MEDIUM,
                    "Contact only through personal accounts", "If the entire process uses personal messaging accounts, verify the recruiter's identity and official company email.");
        }
        if (Boolean.FALSE.equals(request.jobDescriptionClear())) {
            add(signals, 10, "UNCLEAR_JOB_DESCRIPTION", RiskSeverity.MEDIUM,
                    "Unclear job description", "Before the interview, confirm day-to-day duties, reporting line, location, working hours, and performance criteria.");
        }
        if (Boolean.FALSE.equals(request.providesWrittenTerms())) {
            add(signals, 8, "NO_WRITTEN_TERMS", RiskSeverity.LOW,
                    "Written terms missing", "Confirm salary structure, probation, statutory benefits, leave, and start date in writing.");
        }
        if (Boolean.TRUE.equals(request.salaryUnusuallyHigh())) {
            add(signals, 10, "UNUSUAL_SALARY", RiskSeverity.MEDIUM,
                    "Salary appears far above market level", "A high salary is not inherently a problem, but verify its structure, performance conditions, fees, and any sales requirements.");
        }
    }

    private void evaluateCompanyContext(JobRiskAssessmentRequest request, List<WeightedSignal> signals) {
        if (request.registrationDate() != null && request.registrationDate().isAfter(LocalDate.now().minusYears(1))) {
            add(signals, 6, "NEW_COMPANY", RiskSeverity.INFO,
                    "Recently registered company", "A start-up can be reliable, but its shorter operating history makes it important to verify the team, business, and funding arrangements.");
        }
        if (request.employeeCount() != null && request.employeeCount() <= 5) {
            add(signals, 4, "VERY_SMALL_TEAM", RiskSeverity.INFO,
                    "Small published headcount", "A small team is not inherently unreliable. Confirm the responsible manager, employment relationship, and role stability.");
        }
        if (request.registeredCapitalAmount() != null
                && request.registeredCapitalAmount().compareTo(BigDecimal.ZERO) == 0) {
            String currency = request.registeredCapitalCurrency() == null
                    ? ""
                    : " (currency: " + request.registeredCapitalCurrency().trim() + ")";
            add(signals, 4, "ZERO_REGISTERED_CAPITAL", RiskSeverity.INFO,
                    "Registered capital is zero", "Registered capital" + currency + " is background information only and cannot independently establish whether an employer is reliable.");
        }
    }

    private List<String> buildChecklist(JobRiskAssessmentRequest request) {
        List<String> checklist = new ArrayList<>();
        checklist.add("Confirm that the registered company name, recruiting entity, and employment-contract entity are consistent.");
        if (!Boolean.TRUE.equals(request.verifiedBusinessAddress())) {
            checklist.add("Verify the workplace through company registration records and maps, and confirm the floor and contact before an in-person interview.");
        }
        if (!Boolean.TRUE.equals(request.officialWebsite())) {
            checklist.add("Find an official website, company email, or verified recruitment page to confirm the recruiter's identity.");
        }
        if (!Boolean.TRUE.equals(request.jobDescriptionClear())) {
            checklist.add("Ask about daily responsibilities, reporting lines, working hours, salary structure, and performance assessment.");
        }
        if (!Boolean.TRUE.equals(request.providesWrittenTerms())) {
            checklist.add("Before accepting an offer, obtain written terms covering compensation, probation, benefits, and start date.");
        }
        checklist.add("Never provide verification codes or online-banking passwords, and never pay to receive an interview or offer.");
        return List.copyOf(checklist);
    }

    private void add(List<WeightedSignal> signals, int weight, String code, RiskSeverity severity,
                     String title, String explanation) {
        signals.add(new WeightedSignal(weight, new RiskSignalView(code, severity, title, explanation)));
    }

    private record WeightedSignal(int weight, RiskSignalView view) {
    }
}

# Career Offer Compare

## Purpose

The module compares written offers in Mainland China, Hong Kong, and Macao. It keeps stated facts separate from calculated values, estimates, and AI opinion. Missing information remains missing; it is never treated as zero. Reports save the offers, living costs, weights, exchange-rate snapshot, rule versions, and result so that later rate or rule changes do not rewrite history.

The browser entry point is `http://localhost:8080/career/#/offer-compare`. Data is isolated by an anonymous UUID stored in the browser and sent as `X-Career-Workspace`.

## Calculation outline

- Normalise recurring and one-off pay into annual guaranteed, target, and maximum views.
- Apply the selected first-year or long-term period and optionally include equity spread over its vesting period.
- Estimate employee tax and statutory contributions using the rule version effective on the report date.
- Convert values with the saved `CNY per currency unit` exchange-rate snapshot.
- Subtract user-entered living costs and calculate hourly and leave-adjusted views where the required inputs exist.
- Score only the selected dimensions. Weights must total 100. Missing dimension data is disclosed in the report.
- AI advice receives the completed calculation as facts. It must not recalculate values, invent benefits, or predict work-permit outcomes.

## Region logic

Mainland calculations cover resident comprehensive-income tax and Shanghai or Beijing social insurance/housing-fund rule sets. Hong Kong calculations cover salaries tax and MPF. Macao calculations cover professional tax, Social Security Fund contributions, and the employment levy where applicable. The exact versions, effective dates, parameters, sources, and `toVerify` fields are in `src/main/resources/career/offer-rules/rules.json` and are visible on the Rules tab.

Published rule versions are immutable. When a value changes, add a new code and effective date rather than editing a version already used by saved reports.

## Local start and build

Requirements: Java 21, MySQL 8.4, Node/npm, `DATABASE_PASSWORD`, `DEEPSEEK_API_KEY`, and `AI_PROVIDER=deepseek`.

```powershell
./mvnw spring-boot:run
```

Run career backend tests:

```powershell
./mvnw -Dtest='com.amilingo.platform.module.career.**.*Test' -Dsurefire.failIfNoSpecifiedTests=false test
```

Build the standalone career React application:

```powershell
cd src/main/react/latest/career
npm test -- --watchAll=false
npm run build
```

Copy the contents of `build/` into `src/main/resources/static/career-app/`, then restart Spring Boot.

## Known limits

- Mainland: only Shanghai and Beijing 2026 rules are built in. Other cities require user-entered bases. Employer rates are indicative, and the social-insurance base defaults to monthly base salary unless overridden.
- Hong Kong: one assessment year is shown. Provisional-tax timing, housing-benefit rental value, and non-basic allowances not entered by the user are not modelled. The 2026/27 one-off reduction remains a value to verify.
- Macao: professional tax uses the 2026 table, 25% standard deduction, and 30% reduction. Complementary and other taxes are not modelled.
- Equity uses the entered value spread over vesting; tax at vesting is not estimated.
- Cross-border tax residence, immigration eligibility, employer reputation, and the probability of receiving a permit are not assessed.
- AI extraction can be wrong. The user must review the draft against the written offer before saving it.

## Rule sources and effective dates

`rules.json` is the source of truth. Each version contains `effectiveFrom`, optional `effectiveTo`, `sources`, and `toVerify`. The current bundled categories are Mainland IIT (from 2019), Shanghai and Beijing social insurance (2026-07-01 to 2027-06-30), Hong Kong salaries tax and MPF (2026/27), and Macao professional tax/social contributions (2026). Use the Rules API or UI for the full source URLs and publication dates.

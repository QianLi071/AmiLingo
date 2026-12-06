# Career Offer Compare API

Base path: `/api/v1/career/offer-compare`

Except for `GET /weight-factors` and `GET /rules`, every JSON endpoint requires `X-Career-Workspace: <UUID>`. JSON responses use the project envelope: `{ "success": true, "data": ... }`. IDs are strings in JSON.

## Offers

| Method and path | Request | Response data |
| --- | --- | --- |
| `GET /offers` | none | `OfferDto[]` |
| `GET /offers/{id}` | none | `OfferDto` |
| `POST /offers` | `OfferDto` | created `OfferDto` |
| `PUT /offers/{id}` | `OfferDto` | updated `OfferDto` |
| `DELETE /offers/{id}` | none | `null` |
| `POST /offers/from-job/{jobId}` | none | offer draft imported from the job library |
| `POST /offers/samples` | none | three created sample offers |

Minimal create request:

```json
{
  "company": "Example Limited", "title": "Graduate Engineer", "industry": "Technology",
  "region": "HONG_KONG", "city": "Hong Kong", "currency": "HKD",
  "contractType": "PERMANENT", "source": "MANUAL", "verificationStatus": "VERIFIED",
  "ratings": {"GROWTH": 4, "ROLE_FIT": 4},
  "payItems": [{"kind": "BASE", "label": "Base salary", "unit": "MONTHLY", "guaranteedAmount": 30000, "monthsPerYear": 13, "guaranteed": true, "recurring": true, "taxable": true, "cash": true, "status": "CONFIRMED"}],
  "benefits": [],
  "work": {"weeklyHours": 44, "daysPerWeek": 5, "schedule": "STANDARD", "commuteMinutesOneWay": 40, "annualLeaveDays": 12},
  "regionProfile": {"workPermitType": "IANG", "workPermitStatus": "HELD"}
}
```

## AI extraction

| Method and path | Request | Response data |
| --- | --- | --- |
| `POST /extractions` | `ExtractRequest` | `ExtractionView` review draft |
| `GET /extractions` | none | extraction history |
| `POST /extractions/{id}/apply` | reviewed `OfferDto` | saved `OfferDto` |

Text request:

```json
{"text":"Example Limited offers a monthly salary of HKD 30,000 in Hong Kong."}
```

File request:

```json
{"fileName":"offer.pdf","fileDataUrl":"data:application/pdf;base64,JVBERi0x..."}
```

An extraction response contains `id`, `status`, `overallConfidence`, `fileName`, `kind`, `draft`, and `appliedOfferId`. `draft` contains an `offer`, field confidence, missing fields, contract risks, and notes. All generated text is English except a company name retained exactly as supplied.

## Scenarios and weights

| Method and path | Request | Response data |
| --- | --- | --- |
| `GET /scenarios` | none | `ScenarioDto[]` |
| `POST /scenarios` | `ScenarioDto` | created scenario |
| `PUT /scenarios/{id}` | `ScenarioDto` | updated scenario |
| `DELETE /scenarios/{id}` | none | `null` |
| `GET /weight-profiles` | none | `WeightProfileDto[]` |
| `POST /weight-profiles` | `WeightProfileDto` | created profile |
| `PUT /weight-profiles/{id}` | `WeightProfileDto` | updated profile |
| `DELETE /weight-profiles/{id}` | none | `null` |
| `GET /weight-factors` | none | supported factor names |

```json
{"name":"City-centre living","baseCurrency":"HKD","costs":{"101":{"housingMode":"LOCAL","rent":12000,"transport":800,"food":4000,"medical":500,"other":1500}}}
```

```json
{"name":"Balanced","weights":{"INCOME":30,"GROWTH":20,"ROLE_FIT":20,"WORK_LIFE":15,"LOCATION":10,"STABILITY":5}}
```

## Rules and exchange rates

| Method and path | Request | Response data |
| --- | --- | --- |
| `GET /rules` | none | versioned rule parameters, sources, effective dates, and `toVerify` |
| `GET /fx` | none | visible default and workspace-owned snapshots |
| `POST /fx` | `FxSnapshotDto` | saved manual snapshot |

```json
{"asOf":"2026-12-05","valueInCny":{"CNY":1.0,"HKD":0.91,"MOP":0.88},"source":"Entered by the user","manual":true}
```

Rates mean CNY per one unit of the named currency.

## Comparisons, advice, and export

| Method and path | Request | Response data |
| --- | --- | --- |
| `POST /comparisons` | `CompareRequest` | saved comparison and calculated result |
| `GET /comparisons` | none | saved reports |
| `GET /comparisons/{id}` | none | one saved report |
| `DELETE /comparisons/{id}` | none | `null` |
| `POST /comparisons/{id}/recompute` | none | saved result, recomputed result, `identical` |
| `POST /comparisons/{id}/advice` | none | AI advice saved on the report |
| `GET /comparisons/{id}/export.xlsx` | header or `?workspace=<UUID>` | XLSX bytes |

```json
{
  "offerIds":["101","102","103"],
  "costs":{"101":{"housingMode":"LOCAL","rent":12000,"transport":800,"food":4000,"medical":500,"other":1500}},
  "weights":{"INCOME":30,"GROWTH":20,"STABILITY":15,"WORK_LIFE":15,"COMMUTE":10,"BENEFITS":10},
  "fxSnapshotId":"77", "baseCurrency":"HKD", "scoreBasis":"TARGET", "scorePeriod":"LONG_TERM",
  "afterTax":true, "includeEquity":false, "title":"Three-offer comparison"
}
```

`scenarioId` may replace inline `costs`, and `weightProfileId` may replace inline `weights`. A comparison chooses 2–5 distinct offers. `scoreBasis` is `GUARANTEED`, `TARGET`, or `MAX`; `scorePeriod` is `FIRST_YEAR` or `LONG_TERM`.

Advice returns `summary`, `recommendation`, labelled `statements`, per-offer trade-offs/questions/risks, `uncertainties`, `unverifiedNumbers`, and a disclaimer. A malformed AI JSON response is retried once; a second failure returns an English 502 error.

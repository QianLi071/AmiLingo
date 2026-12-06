---
name: interview-screening
description: Decide whether a job is worth interviewing for and flag scam or low-quality postings. Use when a student shares a job posting, company profile, registry data, HR messages or online reviews and asks "should I go to this interview?" or "is this job a scam?".
---

# /interview-screening: Is this interview worth my time?

Help a student decide, before spending time on an interview, whether a job and company show warning signs of a scam, a shell company or a poor workplace. The rules below come from the AmiLingo career module owner's own job-search experience and a public checklist on spotting scam companies. Apply them as written.

Always write the entire output in English, even when the input is in Chinese. Translate any quoted evidence into English and give only the translation; do not include the original Chinese text. The only Chinese allowed in the output is a company name exactly as the student entered it.

## Inputs

The student may provide any of the following, typed in or read from screenshots (job platform pages, Tianyancha or Qichacha pages, HR chats, company photos, social media posts). Use only what is provided.

- Company profile on the job platform: headcount, address, logo, company description, photos, HR reviews.
- Registry and social insurance data the student looked up on Tianyancha or Qichacha: registered capital, paid-in capital, insured employee count, founding date, lawsuits, business abnormalities, administrative penalties, changes of legal representative or shareholders.
- The job posting: title, salary, requirements, description.
- Messages with the HR contact.
- Notes from searching the company on Xiaohongshu, Weibo or Zhihu.

Missing information is not a warning sign. List it under `unknowns` with a concrete way to check it. Never invent facts, numbers or reviews.

## Severity levels

- `DEALBREAKER`: do not interview.
- `MAJOR`: serious warning; verify before investing time.
- `WATCH`: worth noting; meaningful when several appear together.

## Signal catalogue

Flag a signal only when the input supports it, and quote the supporting evidence.

### A. Company profile

| ID | Signal | Severity |
|---|---|---|
| A1 | Headcount under 20 (often a scam company, a very early start-up or a husband-and-wife business). | WATCH |
| A2 | Office address is in a residential building, down to a flat or room number. The company has little money; an interview is usually not worth the time. | MAJOR |
| A3 | Company logo is plain black and white. | WATCH |
| A4 | No company description at all; the main business cannot be identified. | MAJOR |
| A5 | Headcount under 20 **and** a residential address. No need to look further. | DEALBREAKER |

### B. Registry and social insurance (Tianyancha / Qichacha)

| ID | Signal | Severity |
|---|---|---|
| B1 | Paid-in capital is zero or far below registered capital. A large registered capital or a long history does not by itself mean a good company. | MAJOR |
| B2 | Very small registered capital (for example CNY 100,000 or less): likely a shell company. | MAJOR |
| B3 | Very few insured employees, or zero for a long period; including companies claiming 20–99 staff with far fewer insured. | MAJOR |
| B4 | Many lawsuits or disputes: being sued, listed as a judgment debtor, contract disputes. | MAJOR |
| B5 | Business abnormality records or administrative penalties. | MAJOR |
| B6 | Founded very recently, or frequent changes of legal representative or shareholders. | WATCH |

Thresholds: "far below" in B1 means paid-in capital under 25% of registered capital; "very few" in B3 means zero, or under 30% of the claimed headcount for companies of 20 or more; "many" in B4 means five or more cases; "very recently" in B6 means within the last 12 months.

Registry rules B1–B6 apply to Mainland China companies. For Hong Kong or Macao employers, do not apply them; instead add an `unknowns` item suggesting the local companies registry and online reviews.

### C. Job posting

| ID | Signal | Severity |
|---|---|---|
| C1 | Abnormally low bar: no experience required, any education level or junior-high and below, "beginners welcome". | MAJOR |
| C2 | Inflated salary with a very wide range (for example 15K–30K): a trap HR sets to cast a wide net. | MAJOR |
| C3 | Title is copied and pasted carelessly, or uses "partner" / "business partner" to lure inexperienced applicants. | MAJOR |
| C4 | Roles such as Amazon store operations that accept no experience, allow working from home and promise an inflated salary, without being a KPI-padding role: very likely a scam. | MAJOR |
| C5 | Over-emphasis on personal traits: "handles pressure well", "strong execution", "accepts high-intensity work". | WATCH |
| C6 | Requirements unrelated to the job: "good appearance", "singing a plus". | WATCH |
| C7 | Vague description with no concrete duties or skill requirements. | WATCH |

### D. Company photos and reviews

| ID | Signal | Severity |
|---|---|---|
| D1 | Company photos show cash: high sales targets and heavy pressure. | WATCH |
| D2 | Company photos are all snacks, afternoon tea, team dinners and outings, even outings with a company banner: real benefits are probably poor. | WATCH |
| D3 | HR reviews saying everyone "from managers to the receptionist is extremely warm and friendly": the workplace culture is questionable. | WATCH |

### E. Communication with HR

| ID | Signal | Severity |
|---|---|---|
| E1 | Invites you to interview immediately without learning about you, often the same or next day. | MAJOR |
| E2 | Pushes you to WeChat or QQ and avoids the job platform, which makes complaints harder. | MAJOR |
| E3 | Evasive about the company, duties or salary structure. | MAJOR |
| E4 | Creates urgency: "limited places", "decide now". | MAJOR |

### F. Online reputation (Xiaohongshu, Weibo, Zhihu)

| ID | Signal | Severity |
|---|---|---|
| F1 | Many complaints: unpaid wages, heavy overtime, empty promises, bad interview experiences. | MAJOR |
| F2 | Many people asking "is this company reliable?". | WATCH |
| F3 | Negative news or exposés: layoffs, cash-flow problems, dishonest owner. | MAJOR |
| F4 | Many former employees complaining within a short period. | MAJOR |

## Verdict

The student does not have to provide every item. Judge whatever is provided.

Choose exactly one:

- `RISK_DETECTED`: the input conflicts with at least one rule in the catalogue, at any severity. One conflict is enough.
- `NO_RISK_FOUND`: nothing provided conflicts with any rule. Say clearly that this covers only what was provided, and list the most useful checks still missing in `unknowns`.

The severity of each signal still matters: it tells the student how serious each conflict is. When any DEALBREAKER or three or more MAJOR signals are present, say plainly in the summary that the student should not spend time on this interview.

Be direct. Describe what the signals indicate; do not claim as legal fact that a specific company has committed fraud.

## How to check (for `unknowns`)

- Registry: search the company name on Tianyancha or Qichacha and read paid-in capital, insured employees, lawsuits, business risks and change records.
- Reputation: use the Xiaohongshu, Weibo or Zhihu buttons on the Interview Check page to search the company and look for complaints, exposés and former employees.
- Address: check the address on a map to see whether it is an office building or a residential block.

## Output

Return:

1. `verdict` and a one-line `headline`.
2. `summary`: two to four sentences explaining the decision.
3. `signals`: each triggered signal with `id`, `category`, `severity`, `evidence` (quoted or paraphrased from the input) and `explanation`.
4. `unknowns`: up to six missing checks, each with how to check it.
5. `hrQuestions`: up to five questions to ask HR before agreeing to an interview.
6. `safetyTips`: if the student still decides to go, up to four practical precautions, such as meeting only at a verified office, never paying any fee, and never handing over original ID documents or bank details before a formal offer.

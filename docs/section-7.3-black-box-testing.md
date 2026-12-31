# 7.3 Black-Box Testing

This section keeps the same evidence boundary as Sections 7.1 and 7.2: an automated JUnit result, a manual code-path review, and a test design that has not been executed are reported separately. Counts of classes, rules and cases describe the derivations; they are not measured coverage percentages. Where a design note disagrees with the code, the code wins.

All five members follow cql's five-step chain: equivalence classes → boundary values → full decision table → simplification with closure check → cause-effect graph → traced cases. The chain keeps every intermediate artifact so a reviewer can replay the derivation.

### 7.3.1 Equivalence partitioning and boundary values

Equivalence classes are numbered with valid classes first and invalid classes following, `(1)–(17)` in cql's AI chain and wyk's `saveBlocks` chain. Two rules govern case generation: one valid case may cover several not-yet-covered valid classes, while one invalid case covers only a single invalid class so that a failure points to one cause. Boundary values add `min / min+ / nom / max− / max` plus out-of-range points on both sides, assembled under the single-fault assumption (only one variable leaves its valid class at a time).

A concrete example is cql's AI chain. Four conditions (login valid, content compliant, Python healthy, contract correct) give 4 valid classes `(1)–(4)` and 13 invalid classes `(5)–(17)`. Boundary points for content length are `0 / 1 / 2 / 500 / 4999 / 5000 / 5001`, with `5000` accepted and `5001` rejected. Another example is dyy's Career risk grading: `companyName` length `0 / 1 / 128 / 129` (`@Size(max=128)`), `employeeCount` `−1 / 0 / 5 / 6` (`@Min(0)` and `<=5` for the small-team signal), and `score` `24 / 25 / 49 / 50 / 99 / 100`.

### 7.3.2 Decision tables and simplification

cql's AI chain lists 4 condition stubs and 5 action stubs, expanded in binary order to `2⁴ = 16` rules. Evaluation short-circuits from C1 downward: when C1 is false, 8 rules all map to "return 401"; when C1 is true and C2 is false, 4 rules map to "content not compliant"; when C1 and C2 are true and C3 is false, 2 rules map to "degrade to offline score". Simplifying merges these into 5 core rules with a closure check `8 + 4 + 2 + 1 + 1 = 16`, which equals `2⁴` and proves no combination was lost or folded twice. The six "—" don't-care entries are the necessary result of those merges, not arbitrary omissions.

dyy's Career risk grading uses 3 condition stubs (CRITICAL signal present, `score ≥ 50`, `score ≥ 25`) and 4 action stubs (HIGH / MEDIUM / LOW / 400 validation), expanded to `2³ = 8` rules. Three rules are physically impossible (`C2=Y ⇒ C3=Y`, and `C1=Y ⇒ score ≥ 40 ⇒ C3=Y`), matching the way cql's white box excludes impossible combinations. The remaining rules simplify to `R-HIGH (C1 ∨ C2)`, `R-MEDIUM (F F T)`, and `R-LOW (F F F)`, with closure `3 + 1 + 1 + 3 = 8 = 2³`.

wyc's academic modules (Paper `PaperAccessService.requireEdit`, Research `updateTaskProgress`, Patent `payFee`) each use 3 condition stubs and 4 action stubs expanded to `2³ = 8` full decision tables. Their simplifications follow the same short-circuit pattern with n = 3: Paper merges into 4 rules with closure `4 + 1 + 1 + 2 = 8 = 2³` (owner `T — —`, EDITOR `F T T`, VIEWER `F T F`, deny `F F —`); Research closes with `2 + 3 + 1 + 2 = 8 = 2³`, where the out-of-range group is expressed as `¬C3 ∧ (C1∨C2)` because three authorised combinations share that action; Patent closes with `1 + 1 + 2 + 4 = 8 = 2³` (paid, duplicate, deny, missing). Don't-care entries are 3, 2, and 3 respectively. myz's login design follows the same standard: 4 condition stubs and 5 action stubs expand to `2⁴ = 16` rules and simplify to 5 with the same `8 + 4 + 2 + 1 + 1 = 16` closure.

### 7.3.3 Cause-effect graphs

Each chain closes with a cause-effect graph showing causes C, intermediate states M, effects E, and E (mutually exclusive), R (requires), M (masks) constraints. In cql's AI chain, C2 splits into M1a "empty content" and M1b "content too long" under an E constraint, yet both map to the same reject action E3; R requires C1∧C2∧C3∧C4 for success E1, and M masks all other effects when C1 is false. The figures below show the graphs for all five members; wyk's uses the same circle-and-gate notation with the logic gate marked on each link and an M constraint on C1, and wyc's expresses `R(E1 requires C1 ∧ (C2 ∨ (C3 ∧ C4)))`, `M(¬C1 → E2)` and the mutual exclusion of E2/E3/E4.

![cql AI chain cause-effect graph](figures/fig_cql_ai_cause_effect.png)

![dyy Career risk cause-effect graph](figures/fig_dyy_career_cause_effect.png)

![myz login cause-effect graph](figures/fig_myz_login_cause_effect.png)

![wyk saveBlocks cause-effect graph](figures/fig_wyk_bb_cause_effect.png)

![wyc requireEdit cause-effect graph](figures/fig_wyc_bb_cause_effect.png)

### 7.3.4 Cases, results, and analysis

Cases trace back to rule numbers and close on a total count. cql's AI chain has 5 rules → 6 integration cases plus 9 boundary cases = 15. wyk's `saveBlocks` chain has the same 6 + 9 structure and adds a real automated result: `SaveBlocksBlackBoxTest` runs 47 cases with 0 failures and 0 errors. dyy's Career risk design has 5 rule cases (including the 400 path) plus 6 boundary cases = 11, backed by 3 JUnit tests (`marksApplicantFeesAsHighRisk`, `keepsTransparentRecruitmentLowRisk`, `treatsYoungSmallCompanyAsContextRatherThanAutomaticHighRisk`). myz's login design has 5 rule cases plus 8 boundary cases = 13. wyc's academic design has 32 JUnit cases across 6 test classes (Paper 15, Research 5, Patent 12), all passing, with exception paths honestly marked as "code-path review" or "to be tested" rather than automated passes.

The black-box designs exposed real risks: the unauthenticated request path (IT-AI-02), the snake_case contract break (IT-AI-06), the degradation message that never reaches the user (D-05), and the task-progress boundary gap (D-01, corrected in Section 7.8). These are logged as defects and exit criteria for Sprint 3.

**Complete black-box figure set per member.** Each member keeps the whole derivation: numbered equivalence classes, boundary value sets, a full `2ⁿ` decision table with its simplification and closure check, a cause-effect graph with E/R/M constraints, and a case table traced back to rule numbers. The cause-effect graphs are given in Section 7.3.3; the other three figures follow here for all five members in the same order, so each member has the same four black-box figures and the same five-step chain.

**cql — AI grading chain.** Equivalence classes `(1)–(17)` (4 valid, 13 invalid) → boundary points `0 / 1 / 2 / 500 / 4999 / 5000 / 5001` → `2⁴ = 16` rules simplified to 5 with closure `8 + 4 + 2 + 1 + 1 = 16` → cause-effect graph → 6 integration cases plus 9 boundary cases = 15 traced to R1–R5.

![cql equivalence classes](figures/fig_cql_bb_equivalence.png)

![cql boundary value analysis](figures/fig_cql_bb_boundary.png)

![cql decision table, simplification and closure check](figures/fig_cql_bb_decision.png)

**dyy — Career risk grading.** Equivalence classes and boundary sets for `companyName`, `employeeCount` and `score` → `2³ = 8` rules with 3 physically impossible ones → `R-HIGH / R-MEDIUM / R-LOW` and closure `3 + 1 + 1 + 3 = 8` → cause-effect graph → 5 rule cases plus 6 boundary cases = 11, backed by 3 JUnit tests.

![dyy equivalence classes](figures/fig_dyy_bb_equivalence.png)

![dyy boundary value analysis](figures/fig_dyy_bb_boundary.png)

![dyy decision table, simplification and closure check](figures/fig_dyy_bb_decision.png)

**myz — Login design.** Equivalence classes and five-point boundary sets for code length, TTL, cooldown and password length → `2⁴ = 16` rules simplified to 5 with closure `8 + 4 + 2 + 1 + 1 = 16` → cause-effect graph → 5 rule cases plus 8 boundary cases = 13.

![myz equivalence classes](figures/fig_myz_bb_equivalence.png)

![myz boundary value analysis](figures/fig_myz_bb_boundary.png)

![myz decision table, simplification and closure check](figures/fig_myz_bb_decision.png)

**wyk — `saveBlocks` chain.** Equivalence classes `(1)–(17)` → boundary value sets under the single-fault assumption → `2⁴ = 16` rules simplified to 5 with the same closure → cause-effect graph → the same 6 + 9 case structure, with `SaveBlocksBlackBoxTest` running 47 cases with 0 failures and 0 errors.

![wyk equivalence classes](figures/fig_wyk_bb_equivalence.png)

![wyk boundary value analysis](figures/fig_wyk_bb_boundary.png)

![wyk decision table, simplification and closure check](figures/fig_wyk_bb_decision.png)

**wyc — Academic modules.** Paper `PaperAccessService.requireEdit`, Research `updateTaskProgress` and Patent `payFee` each keep a full `2³ = 8` decision table, with closure checks `4 + 1 + 1 + 2 = 8`, `2 + 3 + 1 + 2 = 8` and `1 + 1 + 2 + 4 = 8` → cause-effect graph → 32 JUnit cases across 6 test classes, with exception paths marked as code-path review or to be tested.

![wyc equivalence classes](figures/fig_wyc_bb_equivalence.png)

![wyc boundary value analysis](figures/fig_wyc_bb_boundary.png)

![wyc decision table, simplification and closure check](figures/fig_wyc_bb_decision.png)

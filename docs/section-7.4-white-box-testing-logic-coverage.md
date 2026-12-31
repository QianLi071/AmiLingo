# 7.4 White-Box Testing: Logic Coverage

This section follows the evidence boundary stated in Section 7.1. Coverage is reported as case counts per level and as path sets; no automated coverage tool is involved.

**Preliminaries.** Following the textbook, three preliminaries are prepared before coverage: the CFG, the cyclomatic complexity `V(G)`, and the graph matrix (a square matrix of dimension N where `(i,j)` holds the edge letter from node i to node j). All white-box designs use a stated simplification granularity: compound conditions joined by `&&` or `||` are counted as one decision node, and called sub-methods with no internal throws are compressed into a single sequential block. This keeps the CFG, the graph matrix, and the three `V(G)` formulas consistent.

**Six coverage levels.** The six standards are ordered from weak to strong: statement → decision and condition (parallel) → decision/condition → condition combination → path coverage. Each level has a known weakness. Statement coverage misses a `&&` wrongly written as `||`. Decision coverage misses errors inside a condition. Condition coverage does not guarantee decision coverage. Decision/condition coverage suffers from the masking effect: when A is false, B is not evaluated, so an error inside B is hidden. Condition combination coverage can still miss a path. Path coverage can still miss a condition combination, and loops make the path count explode. Coverage is measured as `items executed at least once / total items`.

**Per-level analysis on cql's `_basic_check`.** The function `writing_service.py:212–245` computes `word_count = len(content.split())`, builds word rules from `word_rules.get(exam_type, (120,180))`, runs `if word_count < min_w` / `elif word_count > max_w`, evaluates a template list comprehension, and ends with `if found`. The simplified CFG has 7 nodes, 9 edges, and 3 single-atom decisions, so `V(G) = 4`. Statement coverage needs 2 cases (the two mutually exclusive if/elif bodies); decision coverage needs 3, because `elif` is skipped when the first `if` is true; condition coverage and decision/condition coverage also need 3 (a degeneracy caused by having no compound condition); combination coverage yields 6 valid combinations after excluding 2 physically impossible ones (`wc < 120` and `wc > 180` cannot both hold); path coverage needs 6. The Analysis for decision/condition coverage explicitly records the masking effect: a `>` wrongly written as `>=`, or reversed min/max config, cannot be found by path `acgi` or `ach` because the `elif` is never evaluated.

**Per-level analysis across the designs.** dyy's `JobRiskAssessmentService.assess` simplified CFG has 9 nodes, 10 edges, and 2 decisions (`critical || score >= 50`, and `score >= 25`), giving `V(G) = 3` with 3 statement / 3 decision / 3 path cases; the per-level Analysis notes that writing `||` as `&&`, or a wrongly capped `Math.min(100, sum)`, can escape the chain. wyc's `PaperAccessService.requireEdit` CFG has 11 nodes, 14 edges, and 4 single-atom decisions, giving `V(G) = 5`, with 3 statement cases and 5 decision/path cases; the Analysis records the masking effect when the owner branch short-circuits the collaborator checks. wyk's `doRegister` and myz's `ProgressAdjuster.decide` follow the same six-level structure with per-level Analysis.

**Honest coverage note.** The repository has no JaCoCo report, so no automated statement or branch coverage percentage can be quoted. Coverage results are expressed as case counts per level and as path sets, not as a measured percentage.

**Complete white-box figure set per member.** Each member keeps the same seven steps: the CFG, `V(G)` checked by three formulas, the graph matrix, six coverage levels with per-level Analysis, a seven-column case table, a basis path set with Input/Output, the N-S minimum case count, and a closing "what these cases cannot find" statement. The CFG figures are given in Section 7.5; the graph matrix and N-S chart for each member follow here, so every member has the same three white-box figures.

**cql — `_basic_check` (N=7, E=9, P=3, `V(G)=4`).** CFG → 7×7 graph matrix with edges `a–i` → three agreeing `V(G)` formulas → six coverage levels with per-level Analysis → seven-column case table → 4 basis paths → N-S minimum of 6 → closing statement on what the cases cannot find.

![cql white-box graph matrix](figures/fig_cql_wb_matrix.png)

![cql white-box N-S chart](figures/fig_cql_wb_ns.png)

**dyy — `JobRiskAssessmentService.assess` (N=9, E=10, P=2, `V(G)=3`).** CFG → 9×9 graph matrix with edges `a–j` → six coverage levels with per-level Analysis → seven-column case table → 3 basis paths → N-S minimum of 3 → closing statement.

![dyy white-box graph matrix](figures/fig_dyy_wb_matrix.png)

![dyy white-box N-S chart](figures/fig_dyy_wb_ns.png)

**myz — `ProgressAdjuster.decide` (N=7, E=11, P=5, `V(G)=6`).** CFG → 7×7 graph matrix with edges `a–k` → six coverage levels, including the masking effect in short-circuit decisions → seven-column case table → 6 basis paths → N-S minimum of 6 → closing statement. A recorded JUnit run gives 16/0/0.

![myz white-box graph matrix](figures/fig_myz_wb_matrix.png)

![myz white-box N-S chart](figures/fig_myz_wb_ns.png)

**wyk — `CompetitionService.doRegister` (N=12, E=16, P=5, `V(G)=6`).** CFG → 12×12 graph matrix with edges `a–p` → six coverage levels → seven-column case table → 6 basis paths backed by 14 `CompetitionServiceTest` cases → N-S minimum of 6 → closing statement.

![wyk white-box graph matrix](figures/fig_wyk_wb_matrix.png)

![wyk white-box N-S chart](figures/fig_wyk_wb_ns.png)

**wyc — `PaperAccessService.requireEdit` (N=11, E=14, P=4, `V(G)=5`).** CFG → 11×11 graph matrix with edges `a–n` → six coverage levels with the owner-branch masking effect → seven-column case table → 5 basis paths (3 by JUnit, 2 by code-path review) → N-S minimum of 5 → closing statement. The secondary chains `updateTaskProgress` (`V(G)=8`) and `payFee` (`V(G)=5`) also carry full six-level coverage, basis path sets and N-S counts, and remain code-path review evidence.

![wyc white-box graph matrix](figures/fig_wyc_wb_matrix.png)

![wyc white-box N-S chart](figures/fig_wyc_wb_ns.png)

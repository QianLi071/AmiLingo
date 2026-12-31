# 7.5 White-Box Testing: Basis Path Testing

This section follows the evidence boundary stated in Section 7.1. A basis path set is a derived design artifact, and the presence of JUnit cases is stated only where those cases actually execute the method.

**Four steps.** Basis path testing follows four steps: draw the CFG; compute `V(G)` to get the upper bound on the number of test cases needed to execute every statement at least once; derive a basis path set in which each independent path introduces at least one new edge; and write Input/Output data for each path.

**Three agreeing formulas.** Every CFG is checked by three formulas that must give the same number: `V(G) = E − N + 2 = P + 1 = number of regions`. If the three disagree, the graph is wrong. The table below summarizes the verified white-box designs.

| Function (member) | N | E | P | V(G) = E−N+2 = P+1 = regions | Basis paths |
|---|---|---|---|---|---|
| `_basic_check` (cql) | 7 | 9 | 3 | 4 | 4 |
| `ProgressAdjuster.decide` (myz) | 7 | 11 | 5 | 6 | 6 |
| `JobRiskAssessmentService.assess` (dyy) | 9 | 10 | 2 | 3 | 3 |
| `CompetitionService.doRegister` (wyk) | 12 | 16 | 5 | 6 | 6 |
| `PaperAccessService.requireEdit` (wyc) | 11 | 14 | 4 | 5 | 5 |
| `ResearchWorkflowService.updateTaskProgress` (wyc) | 15 | 21 | 7 | 8 | 8 |
| `PatentOperationsService.payFee` (wyc) | 13 | 16 | 4 | 5 | 5 |

**Basis path sets and edge closure.** For `_basic_check`, the four independent paths are P1 `acgi`, P2 `befgi`, P3 `bdgi`, P4 `ach`, and their edge sets union to all 9 edges `a–i`; each path introduces at least one new edge (`{a,c,g,i}`, `{b,e,f}`, `{d}`, `{h}`). It is worth noting that 4 basis paths are not the same as 6 path-coverage cases: P1 and P4 are both 100-word inputs and differ only in whether a template is hit, so a basis set guarantees "one new edge per path", not "all combinations". For `ProgressAdjuster.decide`, the six paths are `a b` (pile-up), `a c d` (high intensity), `a c e f` (scenario 2, reduce), `a c e g h` (scenario 1, migrate), `a c e g i j` (scenario 3, accelerate), and `a c e g i k` (NONE), with Input as Metrics values and Output as the scenario and payload JSON. For `doRegister`, the six paths cover PENDING, WAITLIST, REGISTERED, idempotent return, closed, and deadline-passed, and are backed by 14 JUnit cases in `CompetitionServiceTest`.

**CFG figures.** The figures below give the labeled CFGs for all five designs. Each member also has a graph matrix figure, an N-S chart, four black-box figures (equivalence classes, boundary values, decision table with simplification and closure check, cause-effect graph) and the full Input/Output tables in the Chinese test design notes (`组员黑白盒测试_按cql规范.md`), so the seven figures per member follow cql's template.

![cql _basic_check CFG](figures/fig_cql_wb_cfg.png)

![dyy assess CFG](figures/fig_dyy_risk_cfg.png)

![wyk doRegister CFG](figures/fig_wyk_register_cfg.png)

![myz decide CFG](figures/fig_myz_decide_cfg.png)

![wyc requireEdit CFG](figures/fig_wyc_paper_cfg.png)

**N-S minimum case count and three-way comparison.** Using the N-S chart rule (parallel layers multiply, sequential operation boxes add), three counts are reported with their own definitions so they are not confused: basis path testing gives `V(G)` (the upper bound for executing all statements and decisions), path coverage gives all path combinations, and the N-S minimum gives a structural lower bound. For `_basic_check` these are 4, 6, and 6; for `assess` and `requireEdit` all three coincide at 3 and 5 respectively. Each design closes with a "what these cases cannot find" statement, for example: a changed threshold constant, a wrong `Math.min` cap, a `Boolean.TRUE.equals / FALSE.equals` mix-up that silently treats a null signal as passing, or a pessimistic lock that fails only under real concurrency (which a single-thread JUnit cannot detect).

**Evidence boundary.** Among the white-box designs, `_basic_check` and `ProgressAdjuster.decide` have recorded JUnit executions (16/0/0 for the latter). `doRegister` is backed by 14 `CompetitionServiceTest` cases, and `requireEdit` is directly covered on 3 of its 5 paths by JUnit while the other 2 are confirmed by code-path review. The `updateTaskProgress` and `payFee` designs carry full six-level coverage analysis, basis path sets, `V(G)` verified by three formulas and N-S minimum case counts (8 and 5 respectively), but their basis path sets are not marked as automated passes because their test classes do not call those methods directly; they remain code-path review and test-design evidence.

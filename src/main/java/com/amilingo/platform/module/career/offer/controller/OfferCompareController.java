package com.amilingo.platform.module.career.offer.controller;

import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.FxSnapshotDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.OfferDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.ScenarioDto;
import com.amilingo.platform.module.career.offer.dto.OfferDtos.WeightProfileDto;
import com.amilingo.platform.module.career.offer.engine.OfferCompareEngine;
import com.amilingo.platform.module.career.offer.service.OfferAdviceService;
import com.amilingo.platform.module.career.offer.service.OfferComparisonService;
import com.amilingo.platform.module.career.offer.service.OfferComparisonService.CompareRequest;
import com.amilingo.platform.module.career.offer.service.OfferComparisonService.RecomputeResult;
import com.amilingo.platform.module.career.offer.service.OfferComparisonService.SavedComparison;
import com.amilingo.platform.module.career.offer.service.OfferExcelExporter;
import com.amilingo.platform.module.career.offer.service.OfferExtractionService;
import com.amilingo.platform.module.career.offer.service.OfferExtractionService.ExtractRequest;
import com.amilingo.platform.module.career.offer.service.OfferExtractionService.ExtractionView;
import com.amilingo.platform.module.career.offer.service.OfferPreferenceService;
import com.amilingo.platform.module.career.offer.service.OfferRuleService;
import com.amilingo.platform.module.career.offer.service.OfferService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Offer Compare API. There is no login in the career module, so data is scoped by an anonymous workspace id
 * generated in the browser and sent in the X-Career-Workspace header.
 */
@RestController
@RequestMapping("/api/v1/career/offer-compare")
public class OfferCompareController {

    private static final Pattern WORKSPACE = Pattern.compile("^[0-9a-fA-F-]{32,36}$");

    private final OfferService offers;
    private final OfferRuleService rules;
    private final OfferPreferenceService preferences;
    private final OfferComparisonService comparisons;
    private final OfferExtractionService extractions;
    private final OfferAdviceService advice;
    private final OfferExcelExporter excel;

    public OfferCompareController(OfferService offers, OfferRuleService rules, OfferPreferenceService preferences,
                                  OfferComparisonService comparisons, OfferExtractionService extractions,
                                  OfferAdviceService advice, OfferExcelExporter excel) {
        this.offers = offers;
        this.rules = rules;
        this.preferences = preferences;
        this.comparisons = comparisons;
        this.extractions = extractions;
        this.advice = advice;
        this.excel = excel;
    }

    static String ws(String header) {
        if (header == null || !WORKSPACE.matcher(header).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing or invalid workspace id. Reload the page.");
        }
        return header.toLowerCase();
    }

    // ---------------------------------------------------------------- offers

    @GetMapping("/offers")
    public ApiResponse<List<OfferDto>> list(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(offers.list(ws(w)));
    }

    @GetMapping("/offers/{id}")
    public ApiResponse<OfferDto> get(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        return ApiResponse.ok(offers.get(ws(w), id));
    }

    @PostMapping("/offers")
    public ApiResponse<OfferDto> create(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @Valid @RequestBody OfferDto body) {
        return ApiResponse.ok(offers.create(ws(w), body));
    }

    @PutMapping("/offers/{id}")
    public ApiResponse<OfferDto> update(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id,
                                        @Valid @RequestBody OfferDto body) {
        return ApiResponse.ok(offers.update(ws(w), id, body));
    }

    @DeleteMapping("/offers/{id}")
    public ApiResponse<Void> delete(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        offers.delete(ws(w), id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/offers/from-job/{jobId}")
    public ApiResponse<OfferDto> fromJob(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String jobId) {
        return ApiResponse.ok(offers.importJob(ws(w), jobId));
    }

    @PostMapping("/offers/samples")
    public ApiResponse<List<OfferDto>> samples(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(offers.loadSamples(ws(w)));
    }

    // ---------------------------------------------------------------- AI extraction

    @PostMapping("/extractions")
    public ApiResponse<ExtractionView> extract(@RequestHeader(value = "X-Career-Workspace", required = false) String w,
                                               @Valid @RequestBody ExtractRequest body) {
        return ApiResponse.ok(extractions.extract(ws(w), body));
    }

    @GetMapping("/extractions")
    public ApiResponse<List<ExtractionView>> extractionList(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(extractions.list(ws(w)));
    }

    @PostMapping("/extractions/{id}/apply")
    public ApiResponse<OfferDto> apply(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id,
                                       @Valid @RequestBody OfferDto reviewed) {
        return ApiResponse.ok(extractions.apply(ws(w), id, reviewed));
    }

    // ---------------------------------------------------------------- preferences

    @GetMapping("/scenarios")
    public ApiResponse<List<ScenarioDto>> scenarios(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(preferences.scenarios(ws(w)));
    }

    @PostMapping("/scenarios")
    public ApiResponse<ScenarioDto> createScenario(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @Valid @RequestBody ScenarioDto body) {
        return ApiResponse.ok(preferences.saveScenario(ws(w), null, body));
    }

    @PutMapping("/scenarios/{id}")
    public ApiResponse<ScenarioDto> updateScenario(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id,
                                                   @Valid @RequestBody ScenarioDto body) {
        return ApiResponse.ok(preferences.saveScenario(ws(w), id, body));
    }

    @DeleteMapping("/scenarios/{id}")
    public ApiResponse<Void> deleteScenario(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        preferences.deleteScenario(ws(w), id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/weight-profiles")
    public ApiResponse<List<WeightProfileDto>> weights(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(preferences.weightProfiles(ws(w)));
    }

    @PostMapping("/weight-profiles")
    public ApiResponse<WeightProfileDto> createWeights(@RequestHeader(value = "X-Career-Workspace", required = false) String w,
                                                       @Valid @RequestBody WeightProfileDto body) {
        return ApiResponse.ok(preferences.saveWeights(ws(w), null, body));
    }

    @PutMapping("/weight-profiles/{id}")
    public ApiResponse<WeightProfileDto> updateWeights(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id,
                                                       @Valid @RequestBody WeightProfileDto body) {
        return ApiResponse.ok(preferences.saveWeights(ws(w), id, body));
    }

    @DeleteMapping("/weight-profiles/{id}")
    public ApiResponse<Void> deleteWeights(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        preferences.deleteWeights(ws(w), id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/weight-factors")
    public ApiResponse<List<String>> factors() {
        return ApiResponse.ok(OfferCompareEngine.WEIGHT_FACTORS);
    }

    // ---------------------------------------------------------------- rules and FX

    @GetMapping("/rules")
    public ApiResponse<List<OfferRuleService.RuleView>> ruleList() {
        return ApiResponse.ok(rules.listRules());
    }

    @GetMapping("/fx")
    public ApiResponse<List<FxSnapshotDto>> fx(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(rules.fxList(ws(w)));
    }

    @PostMapping("/fx")
    public ApiResponse<FxSnapshotDto> saveFx(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @Valid @RequestBody FxSnapshotDto body) {
        return ApiResponse.ok(rules.saveManual(ws(w), body));
    }

    // ---------------------------------------------------------------- comparisons

    @PostMapping("/comparisons")
    public ApiResponse<SavedComparison> compare(@RequestHeader(value = "X-Career-Workspace", required = false) String w,
                                                @Valid @RequestBody CompareRequest body) {
        return ApiResponse.ok(comparisons.run(ws(w), body));
    }

    @GetMapping("/comparisons")
    public ApiResponse<List<SavedComparison>> comparisonList(@RequestHeader(value = "X-Career-Workspace", required = false) String w) {
        return ApiResponse.ok(comparisons.list(ws(w)));
    }

    @GetMapping("/comparisons/{id}")
    public ApiResponse<SavedComparison> comparison(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        return ApiResponse.ok(comparisons.get(ws(w), id));
    }

    @DeleteMapping("/comparisons/{id}")
    public ApiResponse<Void> deleteComparison(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        comparisons.delete(ws(w), id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/comparisons/{id}/recompute")
    public ApiResponse<RecomputeResult> recompute(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        return ApiResponse.ok(comparisons.recompute(ws(w), id));
    }

    @PostMapping("/comparisons/{id}/advice")
    public ApiResponse<OfferAdviceService.Advice> advice(@RequestHeader(value = "X-Career-Workspace", required = false) String w, @PathVariable String id) {
        String workspace = ws(w);
        SavedComparison saved = comparisons.get(workspace, id);
        OfferAdviceService.Advice result = advice.advise(saved.result());
        comparisons.saveAdvice(workspace, id, result);
        return ApiResponse.ok(result);
    }

    /** Excel download. The workspace is passed as a query parameter because a plain link cannot send headers. */
    @GetMapping("/comparisons/{id}/export.xlsx")
    public ResponseEntity<byte[]> export(@RequestHeader(value = "X-Career-Workspace", required = false) String w,
                                         @org.springframework.web.bind.annotation.RequestParam(value = "workspace", required = false) String q,
                                         @PathVariable String id) {
        SavedComparison saved = comparisons.get(ws(w != null ? w : q), id);
        byte[] file = excel.export(saved.title(), saved.result());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("offer-comparison-" + saved.id() + ".xlsx", StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }
}

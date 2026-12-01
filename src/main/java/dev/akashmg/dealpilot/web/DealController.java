package dev.akashmg.dealpilot.web;

import dev.akashmg.dealpilot.ai.ExtractorRouter;
import dev.akashmg.dealpilot.domain.ActivityType;
import dev.akashmg.dealpilot.service.DealService;
import dev.akashmg.dealpilot.service.PipelineService;
import dev.akashmg.dealpilot.service.Views.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DealController {

    public record CreateDealRequest(@NotBlank String company, @NotBlank String title, String contactName,
                                    String contactEmail, String owner, BigDecimal amount) {}

    public record ActivityRequest(@NotNull ActivityType type, @NotBlank String text) {}

    private final DealService deals;
    private final PipelineService pipeline;
    private final ExtractorRouter extractor;

    public DealController(DealService deals, PipelineService pipeline, ExtractorRouter extractor) {
        this.deals = deals;
        this.pipeline = pipeline;
        this.extractor = extractor;
    }

    @GetMapping("/deals")
    public List<DealView> list(@RequestParam(required = false) String company) {
        return deals.list(company);
    }

    @GetMapping("/deals/{id}")
    public DealDetail get(@PathVariable long id) {
        return deals.get(id);
    }

    @PostMapping("/deals")
    @ResponseStatus(HttpStatus.CREATED)
    public DealView create(@Valid @RequestBody CreateDealRequest r) {
        return deals.create(r.company(), r.title(), r.contactName(), r.contactEmail(), r.owner(), r.amount());
    }

    @PostMapping("/deals/{id}/activities")
    public IngestResult logActivity(@PathVariable long id, @Valid @RequestBody ActivityRequest r) {
        return deals.ingest(id, r.type(), r.text());
    }

    @GetMapping("/pipeline/risks")
    public List<RiskItem> risks() {
        return pipeline.risks();
    }

    @GetMapping("/pipeline/summary")
    public PipelineSummary summary() {
        return pipeline.summary();
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("extractor", extractor.llmEnabled() ? "claude" : "rules");
    }
}

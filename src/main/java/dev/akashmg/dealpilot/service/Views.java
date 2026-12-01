package dev.akashmg.dealpilot.service;

import dev.akashmg.dealpilot.domain.Activity;
import dev.akashmg.dealpilot.domain.Deal;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Read models returned by the REST API and the MCP tools. */
public final class Views {
    private Views() {}

    public record DealView(Long id, String company, String title, String contactName, String contactEmail,
                           String owner, BigDecimal amount, String stage, String nextStep, LocalDate nextStepDue,
                           List<String> risks, Instant lastActivityAt) {
        public static DealView of(Deal d) {
            return new DealView(d.getId(), d.getCompany(), d.getTitle(), d.getContactName(), d.getContactEmail(),
                    d.getOwner(), d.getAmount(), d.getStage().name(), d.getNextStep(), d.getNextStepDue(),
                    List.copyOf(d.getRisks()), d.getLastActivityAt());
        }
    }

    public record ActivityView(Long id, String type, String summary, String stageBefore, String stageAfter,
                               String reasoning, String extractor, double confidence, Instant createdAt,
                               String rawText) {
        public static ActivityView of(Activity a) {
            return new ActivityView(a.getId(), a.getType().name(), a.getSummary(),
                    a.getStageBefore() == null ? null : a.getStageBefore().name(),
                    a.getStageAfter() == null ? null : a.getStageAfter().name(),
                    a.getReasoning(), a.getExtractor(), a.getConfidence(), a.getCreatedAt(), a.getRawText());
        }
    }

    public record DealDetail(DealView deal, List<ActivityView> activities) {}

    public record IngestResult(DealView deal, ActivityView activity, boolean stageChanged, String note) {}

    public record RiskItem(Long dealId, String company, String title, String stage, String risk) {}

    public record StageTotal(String stage, long deals, BigDecimal amount) {}

    public record PipelineSummary(long openDeals, BigDecimal openAmount, List<StageTotal> byStage, int riskCount) {}
}

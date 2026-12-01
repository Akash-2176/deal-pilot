package dev.akashmg.dealpilot.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

/**
 * What the extractor pulled out of one email thread or call note.
 * Also used as the structured-output schema for the Claude call.
 */
public record DealInsight(
        @JsonPropertyDescription("One or two plain sentences on what happened in this conversation.")
        String summary,
        @JsonPropertyDescription("Stage the deal should be in after this conversation. One of LEAD, QUALIFIED, DEMO, PROPOSAL, NEGOTIATION, CLOSED_WON, CLOSED_LOST, or UNCHANGED if the text gives no signal.")
        String stage,
        @JsonPropertyDescription("Short reason for the stage choice, quoting the signal from the text.")
        String stageReason,
        @JsonPropertyDescription("The single next action the seller should take, as an instruction. Empty string if none.")
        String nextStep,
        @JsonPropertyDescription("Due date for the next step as yyyy-MM-dd, resolved against today's date. Empty string if no date is implied.")
        String nextStepDue,
        @JsonPropertyDescription("Pipeline risks raised in the text, each a short phrase such as 'Budget freeze until Q2' or 'Evaluating a competitor'. Empty list if none.")
        List<String> risks,
        @JsonPropertyDescription("Confidence in the stage call, from 0 to 1.")
        double confidence) {

    public DealInsight {
        summary = summary == null ? "" : summary.trim();
        stage = stage == null || stage.isBlank() ? "UNCHANGED" : stage.trim().toUpperCase();
        stageReason = stageReason == null ? "" : stageReason.trim();
        nextStep = nextStep == null ? "" : nextStep.trim();
        nextStepDue = nextStepDue == null ? "" : nextStepDue.trim();
        risks = risks == null ? List.of() : List.copyOf(risks);
        confidence = Math.max(0, Math.min(1, confidence));
    }
}

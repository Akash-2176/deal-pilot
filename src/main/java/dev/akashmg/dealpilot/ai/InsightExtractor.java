package dev.akashmg.dealpilot.ai;

public interface InsightExtractor {
    /** Name shown in the activity log, so a reviewer can see which path made the call. */
    String name();

    DealInsight extract(String text, ExtractionContext context);
}

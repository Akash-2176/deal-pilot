package dev.akashmg.dealpilot.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Uses Claude when an API key is configured and falls back to the rule-based
 * extractor if the call fails, so logging an activity never breaks.
 */
public class ExtractorRouter {

    public record Result(DealInsight insight, String extractorName, String note) {}

    private static final Logger log = LoggerFactory.getLogger(ExtractorRouter.class);

    private final InsightExtractor primary;   // may be null when no key is set
    private final InsightExtractor fallback;

    public ExtractorRouter(InsightExtractor primary, InsightExtractor fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    public boolean llmEnabled() {
        return primary != null;
    }

    public Result extract(String text, ExtractionContext ctx) {
        if (primary != null) {
            try {
                return new Result(primary.extract(text, ctx), primary.name(), null);
            } catch (RuntimeException e) {
                log.warn("LLM extraction failed, using rules instead: {}", e.getMessage());
                return new Result(fallback.extract(text, ctx), fallback.name(),
                        "LLM call failed (" + e.getClass().getSimpleName() + "), used rules instead");
            }
        }
        return new Result(fallback.extract(text, ctx), fallback.name(), null);
    }
}

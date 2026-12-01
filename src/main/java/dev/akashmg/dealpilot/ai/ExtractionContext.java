package dev.akashmg.dealpilot.ai;

import dev.akashmg.dealpilot.domain.ActivityType;
import dev.akashmg.dealpilot.domain.Stage;
import java.time.LocalDate;

/** What the extractor knows about the deal before reading the new text. */
public record ExtractionContext(String company, String dealTitle, Stage currentStage, ActivityType type, LocalDate today) {}

package dev.akashmg.dealpilot.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** One email thread or call note, plus what the extractor decided from it. */
@Entity
public class Activity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Deal deal;

    @Enumerated(EnumType.STRING)
    private ActivityType type;

    @Lob
    @Column(nullable = false)
    private String rawText;

    @Column(length = 1000)
    private String summary;

    @Enumerated(EnumType.STRING)
    private Stage stageBefore;

    @Enumerated(EnumType.STRING)
    private Stage stageAfter;

    @Column(length = 1000)
    private String reasoning;

    private String extractor;
    private double confidence;
    private Instant createdAt = Instant.now();

    protected Activity() {}

    public Activity(ActivityType type, String rawText) {
        this.type = type;
        this.rawText = rawText;
    }

    public Long getId() { return id; }
    public Deal getDeal() { return deal; }
    public ActivityType getType() { return type; }
    public String getRawText() { return rawText; }
    public String getSummary() { return summary; }
    public Stage getStageBefore() { return stageBefore; }
    public Stage getStageAfter() { return stageAfter; }
    public String getReasoning() { return reasoning; }
    public String getExtractor() { return extractor; }
    public double getConfidence() { return confidence; }
    public Instant getCreatedAt() { return createdAt; }

    void setDeal(Deal deal) { this.deal = deal; }
    public void setSummary(String summary) { this.summary = summary; }
    public void setStageBefore(Stage stageBefore) { this.stageBefore = stageBefore; }
    public void setStageAfter(Stage stageAfter) { this.stageAfter = stageAfter; }
    public void setReasoning(String reasoning) { this.reasoning = reasoning; }
    public void setExtractor(String extractor) { this.extractor = extractor; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

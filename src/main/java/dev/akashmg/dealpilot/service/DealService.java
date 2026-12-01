package dev.akashmg.dealpilot.service;

import dev.akashmg.dealpilot.ai.DealInsight;
import dev.akashmg.dealpilot.ai.ExtractionContext;
import dev.akashmg.dealpilot.ai.ExtractorRouter;
import dev.akashmg.dealpilot.domain.*;
import dev.akashmg.dealpilot.service.Views.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DealService {

    private final DealRepository deals;
    private final ExtractorRouter extractor;
    private final Clock clock;

    public DealService(DealRepository deals, ExtractorRouter extractor, Clock clock) {
        this.deals = deals;
        this.extractor = extractor;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DealView> list(String companyFilter) {
        List<Deal> found = companyFilter == null || companyFilter.isBlank()
                ? deals.findAllByOrderByLastActivityAtDesc()
                : deals.findByCompanyContainingIgnoreCase(companyFilter.trim());
        return found.stream().map(DealView::of).toList();
    }

    @Transactional(readOnly = true)
    public DealDetail get(long id) {
        Deal d = find(id);
        return new DealDetail(DealView.of(d), d.getActivities().stream().map(ActivityView::of).toList());
    }

    @Transactional
    public DealView create(String company, String title, String contactName, String contactEmail, String owner,
                           BigDecimal amount) {
        Deal d = new Deal(company, title, contactName, contactEmail, owner, amount);
        d.setCreatedAt(clock.instant());
        d.setLastActivityAt(clock.instant());
        return DealView.of(deals.save(d));
    }

    /** Reads a conversation, logs it as an activity and applies what the extractor found to the deal. */
    @Transactional
    public IngestResult ingest(long dealId, ActivityType type, String text) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("text is empty");
        Deal deal = find(dealId);
        LocalDate today = LocalDate.now(clock);
        Stage before = deal.getStage();

        ExtractorRouter.Result result = extractor.extract(text,
                new ExtractionContext(deal.getCompany(), deal.getTitle(), before, type, today));
        DealInsight insight = result.insight();

        List<String> notes = new ArrayList<>();
        Stage after = decideStage(before, insight.stage(), notes);
        deal.setStage(after);

        if (!insight.nextStep().isBlank()) {
            deal.setNextStep(insight.nextStep());
            deal.setNextStepDue(parseDate(insight.nextStepDue()));
        }
        deal.getRisks().addAll(insight.risks());
        if (after.isClosed()) deal.getRisks().clear();
        Instant now = clock.instant();
        deal.setLastActivityAt(now);

        Activity activity = new Activity(type, text);
        activity.setSummary(insight.summary());
        activity.setStageBefore(before);
        activity.setStageAfter(after);
        activity.setExtractor(result.extractorName());
        activity.setConfidence(insight.confidence());
        activity.setCreatedAt(now);
        if (result.note() != null) notes.add(result.note());
        String reasoning = insight.stageReason() + (notes.isEmpty() ? "" : " " + String.join(" ", notes));
        activity.setReasoning(reasoning.trim());
        deal.addActivity(activity);
        deals.flush(); // deal is managed, so the new activity is persisted by cascade and gets its id

        return new IngestResult(DealView.of(deal), ActivityView.of(activity), before != after,
                notes.isEmpty() ? null : String.join(" ", notes));
    }

    /** Deals only move forward. A step back is kept as a note, not applied. */
    static Stage decideStage(Stage current, String proposed, List<String> notes) {
        if (proposed == null || proposed.equals("UNCHANGED")) return current;
        Stage target;
        try {
            target = Stage.valueOf(proposed);
        } catch (IllegalArgumentException e) {
            notes.add("Ignored unknown stage " + proposed + ".");
            return current;
        }
        if (current.isClosed()) {
            if (target != current) notes.add("Deal is already " + current + ", stage left as is.");
            return current;
        }
        if (target == Stage.CLOSED_LOST || target.ordinal() > current.ordinal()) return target;
        if (target != current) notes.add("Text suggested " + target + " but deals don't move back, kept " + current + ".");
        return current;
    }

    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    Deal find(long id) {
        return deals.findById(id).orElseThrow(() -> new NoSuchElementException("No deal with id " + id));
    }
}

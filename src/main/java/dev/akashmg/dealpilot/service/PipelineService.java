package dev.akashmg.dealpilot.service;

import dev.akashmg.dealpilot.domain.Deal;
import dev.akashmg.dealpilot.domain.DealRepository;
import dev.akashmg.dealpilot.domain.Stage;
import dev.akashmg.dealpilot.service.Views.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PipelineService {

    private final DealRepository deals;
    private final Clock clock;
    private final int staleDays;

    public PipelineService(DealRepository deals, Clock clock, @Value("${dealpilot.stale-days:14}") int staleDays) {
        this.deals = deals;
        this.clock = clock;
        this.staleDays = staleDays;
    }

    /** Stored risks from conversations plus computed ones: stale deals, overdue or missing next steps. */
    @Transactional(readOnly = true)
    public List<RiskItem> risks() {
        LocalDate today = LocalDate.now(clock);
        List<RiskItem> out = new ArrayList<>();
        for (Deal d : deals.findAllByOrderByLastActivityAtDesc()) {
            if (d.getStage().isClosed()) continue;
            long idle = Duration.between(d.getLastActivityAt(), clock.instant()).toDays();
            if (idle >= staleDays) out.add(item(d, "No activity for " + idle + " days"));
            if (d.getNextStep() == null || d.getNextStep().isBlank()) out.add(item(d, "No next step set"));
            else if (d.getNextStepDue() != null && d.getNextStepDue().isBefore(today))
                out.add(item(d, "Next step overdue since " + d.getNextStepDue()));
            d.getRisks().forEach(r -> out.add(item(d, r)));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public PipelineSummary summary() {
        List<Deal> all = deals.findAll();
        List<StageTotal> byStage = new ArrayList<>();
        for (Stage s : Stage.values()) {
            List<Deal> inStage = all.stream().filter(d -> d.getStage() == s).toList();
            byStage.add(new StageTotal(s.name(), inStage.size(), sum(inStage)));
        }
        List<Deal> open = all.stream().filter(d -> !d.getStage().isClosed()).toList();
        return new PipelineSummary(open.size(), sum(open), byStage, risks().size());
    }

    private static BigDecimal sum(List<Deal> list) {
        return list.stream().map(Deal::getAmount).filter(a -> a != null).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static RiskItem item(Deal d, String risk) {
        return new RiskItem(d.getId(), d.getCompany(), d.getTitle(), d.getStage().name(), risk);
    }
}

package dev.akashmg.dealpilot.web;

import dev.akashmg.dealpilot.domain.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Sample pipeline so the dashboard and MCP tools have something to show. All names are made up. */
@Configuration
@Profile("!test")
public class SeedData {

    @Bean
    CommandLineRunner seed(DealRepository repo, Clock clock) {
        return args -> {
            if (repo.count() > 0) return;
            Instant now = clock.instant();
            LocalDate today = LocalDate.now(clock);

            repo.save(deal("Northwind Logistics", "Fleet ops CRM rollout", "Priya Raman", "priya@northwind.example",
                    "180000", Stage.DEMO, "Send the recorded demo and a pilot plan", today.plusDays(2),
                    now.minus(Duration.ofDays(1)), ActivityType.CALL_NOTE,
                    "Discovery call went well. They want a demo for the ops team on Thursday.",
                    "Discovery call went well, demo booked with the ops team."));
            repo.save(deal("Kaveri Foods", "Distributor sales pipeline", "Arjun Mehta", "arjun@kaveri.example",
                    "95000", Stage.PROPOSAL, "Follow up on the proposal", today.minusDays(3),
                    now.minus(Duration.ofDays(9)), ActivityType.EMAIL,
                    "Thanks for the proposal. We are also evaluating another vendor and will get back.",
                    "Proposal received, they are comparing with another vendor."));
            Deal brightpath = deal("Brightpath Schools", "Admissions CRM", "Meera Iyer", "meera@brightpath.example",
                    "60000", Stage.QUALIFIED, null, null,
                    now.minus(Duration.ofDays(21)), ActivityType.EMAIL,
                    "Budget is approved for next year. Current tool is a spreadsheet.",
                    "Need confirmed, budget approved, still on spreadsheets.");
            repo.save(brightpath);
            repo.save(deal("Zenith Clinics", "Patient outreach CRM", "Dr. Kavya Nair", "kavya@zenith.example",
                    "240000", Stage.NEGOTIATION, "Send redlined MSA back to legal", today.plusDays(5),
                    now.minus(Duration.ofDays(2)), ActivityType.MEETING_NOTE,
                    "Legal review of the MSA started. Security review pending on their side.",
                    "MSA in legal review, security review still pending."));
            repo.save(deal("Trident Steel", "Dealer network CRM", "Rahul Das", "rahul@trident.example",
                    "120000", Stage.LEAD, "Book a discovery call", today.plusDays(1),
                    now.minus(Duration.ofHours(5)), ActivityType.EMAIL,
                    "Inbound from the website. Interested in dealer tracking.",
                    "Inbound lead interested in dealer tracking."));
        };
    }

    private static Deal deal(String company, String title, String contact, String email, String amount, Stage stage,
                             String nextStep, LocalDate due, Instant lastActivity, ActivityType type, String raw,
                             String summary) {
        Deal d = new Deal(company, title, contact, email, "Akash", new BigDecimal(amount));
        d.setStage(stage);
        d.setNextStep(nextStep);
        d.setNextStepDue(due);
        d.setCreatedAt(lastActivity.minus(Duration.ofDays(10)));
        d.setLastActivityAt(lastActivity);
        if (raw.contains("another vendor")) d.getRisks().add("Evaluating a competitor");
        if (raw.contains("Security review")) d.getRisks().add("Security review pending");
        Activity a = new Activity(type, raw);
        a.setSummary(summary);
        a.setStageBefore(stage);
        a.setStageAfter(stage);
        a.setExtractor("seed");
        a.setConfidence(1);
        a.setCreatedAt(lastActivity);
        d.addActivity(a);
        return d;
    }
}

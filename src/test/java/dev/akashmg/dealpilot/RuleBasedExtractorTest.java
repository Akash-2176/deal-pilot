package dev.akashmg.dealpilot;

import static org.assertj.core.api.Assertions.assertThat;

import dev.akashmg.dealpilot.ai.DealInsight;
import dev.akashmg.dealpilot.ai.ExtractionContext;
import dev.akashmg.dealpilot.ai.RuleBasedExtractor;
import dev.akashmg.dealpilot.domain.ActivityType;
import dev.akashmg.dealpilot.domain.Stage;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RuleBasedExtractorTest {

    private final RuleBasedExtractor rules = new RuleBasedExtractor();
    private final LocalDate monday = LocalDate.of(2026, 11, 30);

    private DealInsight run(String text, Stage current) {
        return rules.extract(text, new ExtractionContext("Acme", "CRM", current, ActivityType.EMAIL, monday));
    }

    @Test
    void pricingRequestMovesToProposalWithDueDate() {
        DealInsight i = run("Great demo yesterday. Can you send the pricing by Friday? We are also evaluating HubSpot.",
                Stage.DEMO);
        assertThat(i.stage()).isEqualTo("PROPOSAL");
        assertThat(i.nextStep()).contains("pricing");
        assertThat(i.nextStepDue()).isEqualTo("2026-12-04");
        assertThat(i.risks()).contains("Evaluating a competitor");
    }

    @Test
    void signedContractIsClosedWon() {
        DealInsight i = run("Good news, legal has signed the contract and the PO has been raised.", Stage.NEGOTIATION);
        assertThat(i.stage()).isEqualTo("CLOSED_WON");
    }

    @Test
    void noSignalKeepsStage() {
        DealInsight i = run("Thanks for the note, talk soon.", Stage.QUALIFIED);
        assertThat(i.stage()).isEqualTo("UNCHANGED");
        assertThat(i.confidence()).isLessThan(0.5);
    }

    @Test
    void budgetFreezeAndDelayAreRisks() {
        DealInsight i = run("We have a budget freeze until April, so we need to push it to next quarter.", Stage.PROPOSAL);
        assertThat(i.risks()).contains("Budget freeze or cut", "Timeline slipping");
    }
}

package dev.akashmg.dealpilot.ai;

import dev.akashmg.dealpilot.domain.Stage;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keyword and pattern based extractor. Runs with no API key, and is the
 * fallback when the LLM call fails or refuses. Deliberately simple and explainable.
 */
public class RuleBasedExtractor implements InsightExtractor {

    private record StageRule(Stage stage, List<String> cues) {}

    // Checked strongest first: a "signed" beats a "pricing" mention in the same thread.
    private static final List<StageRule> STAGE_RULES = List.of(
            new StageRule(Stage.CLOSED_LOST, List.of("went with another", "chose another", "not moving forward",
                    "decided against", "no longer interested", "going with a different", "decided to go with")),
            new StageRule(Stage.CLOSED_WON, List.of("has signed", "have signed", "signed the contract", "contract is signed",
                    "purchase order", "po is raised", "po has been", "welcome aboard", "let's kick off", "lets kick off")),
            new StageRule(Stage.NEGOTIATION, List.of("redline", "legal review", "msa", "procurement", "discount",
                    "contract", "payment terms", "negotiat")),
            new StageRule(Stage.PROPOSAL, List.of("proposal", "quote", "pricing", "commercials", "price sheet", "sow")),
            new StageRule(Stage.DEMO, List.of("demo", "walkthrough", "walk through", "pilot", "trial", "poc")),
            new StageRule(Stage.QUALIFIED, List.of("budget", "decision maker", "use case", "pain point", "timeline",
                    "requirements", "current tool")));

    private static final Map<String, List<String>> RISK_RULES = new LinkedHashMap<>();
    static {
        RISK_RULES.put("Budget freeze or cut", List.of("budget freeze", "budget cut", "frozen budget", "no budget"));
        RISK_RULES.put("Evaluating a competitor", List.of("competitor", "also evaluating", "looking at other",
                "other vendors", "comparing with", "salesforce", "hubspot"));
        RISK_RULES.put("Timeline slipping", List.of("delay", "push it to", "pushed to", "next quarter", "on hold",
                "revisit later", "not a priority"));
        RISK_RULES.put("Security review pending", List.of("security review", "infosec", "soc 2", "soc2", "dpa"));
        RISK_RULES.put("Decision maker not engaged", List.of("not the decision maker", "check with my boss",
                "loop in my", "need approval from", "run it by"));
        RISK_RULES.put("Price objection", List.of("too expensive", "over budget", "pricey", "cheaper option", "out of our range"));
        RISK_RULES.put("Champion leaving", List.of("leaving the company", "my last day", "moving to a new role"));
    }

    // An ask aimed at the seller becomes the next step as written.
    private static final List<String> ASK_CUES = List.of("can you", "could you", "please send", "please share",
            "send over", "send us", "send me", "share the", "next step", "let's", "lets", "schedule", "book a");
    // A commitment from the other side becomes something to follow up on.
    private static final List<String> COMMITMENT_CUES = List.of("will send", "i'll send", "we'll send", "we will",
            "i will", "will get back", "will share", "will review");

    private static final Pattern ISO_DATE = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?])\\s+|\\n+");

    @Override
    public String name() {
        return "rules";
    }

    @Override
    public DealInsight extract(String text, ExtractionContext ctx) {
        String lower = text.toLowerCase(Locale.ROOT);

        Stage stage = null;
        String stageCue = null;
        for (StageRule rule : STAGE_RULES) {
            for (String cue : rule.cues()) {
                if (lower.contains(cue)) {
                    stage = rule.stage();
                    stageCue = cue;
                    break;
                }
            }
            if (stage != null) break;
        }

        List<String> risks = new ArrayList<>();
        RISK_RULES.forEach((risk, cues) -> {
            if (cues.stream().anyMatch(lower::contains)) risks.add(risk);
        });

        List<String> sentences = sentences(text);
        String nextStep = sentences.stream()
                .filter(s -> containsAny(s, ASK_CUES))
                .findFirst()
                .or(() -> sentences.stream().filter(s -> containsAny(s, COMMITMENT_CUES)).findFirst()
                        .map(s -> "Follow up: " + s))
                .map(RuleBasedExtractor::trimTo200)
                .orElse("");
        LocalDate due = nextStep.isEmpty() ? null : resolveDate(nextStep.toLowerCase(Locale.ROOT), ctx.today());
        if (due == null && !nextStep.isEmpty()) due = resolveDate(lower, ctx.today());

        String summary = trimTo200(String.join(" ", sentences.subList(0, Math.min(2, sentences.size()))));
        double confidence = stage == null ? 0.3 : 0.6;

        return new DealInsight(
                summary,
                stage == null ? "UNCHANGED" : stage.name(),
                stage == null ? "No clear stage signal in the text." : "Matched the phrase \"" + stageCue + "\".",
                nextStep,
                due == null ? "" : due.toString(),
                risks,
                confidence);
    }

    static LocalDate resolveDate(String lower, LocalDate today) {
        Matcher iso = ISO_DATE.matcher(lower);
        if (iso.find()) {
            try {
                return LocalDate.parse(iso.group(1));
            } catch (DateTimeParseException ignored) {
                // fall through to relative phrases
            }
        }
        if (lower.contains("tomorrow")) return today.plusDays(1);
        if (lower.contains("today") || lower.contains("eod")) return today;
        if (lower.contains("next week")) return today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        if (lower.contains("end of month") || lower.contains("month end")) return today.with(TemporalAdjusters.lastDayOfMonth());
        for (DayOfWeek day : DayOfWeek.values()) {
            String name = day.name().toLowerCase(Locale.ROOT);
            if (lower.contains(name)) return today.with(TemporalAdjusters.next(day));
        }
        return null;
    }

    private static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        for (String s : SENTENCE_SPLIT.split(text.trim())) {
            String t = s.trim();
            // skip greetings, sign-offs and quoted-reply headers
            if (t.isEmpty() || t.length() < 12 || t.startsWith(">") || t.toLowerCase(Locale.ROOT).startsWith("on ")
                    && t.contains("wrote")) continue;
            out.add(t);
        }
        return out;
    }

    private static boolean containsAny(String s, List<String> cues) {
        String lower = s.toLowerCase(Locale.ROOT);
        return cues.stream().anyMatch(lower::contains);
    }

    private static String trimTo200(String s) {
        return s.length() <= 200 ? s : s.substring(0, 197) + "...";
    }
}

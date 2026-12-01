# DealPilot

A small AI CRM built in Spring Boot. Paste an email thread or call notes against a deal and DealPilot works out what changed: the stage, the next step and its due date, and any risks. Every change is logged with the reason behind it, and the whole pipeline is exposed as an MCP server, so an agent like Claude Code can read and update deals directly.

I built this to learn the AI-native CRM space.

## What it does

- **Reads conversations, updates deals.** Log an email, call note or meeting note. The extractor decides the new stage, the next step, the due date ("by Friday" becomes a real date) and any risks (budget freeze, competitor, security review, slipping timeline).
- **Explains every move.** Each activity stores the stage before and after, which extractor made the call, its confidence and the reason ("Matched the phrase 'redline'" or the model's own reason).
- **Never drags a deal backwards.** If a later email sounds like an earlier stage, the stage stays and a note explains why.
- **Flags pipeline risk.** Deals with no activity for 14+ days, overdue or missing next steps, and risks raised in conversations.
- **MCP server built in.** `POST /mcp` speaks MCP over Streamable HTTP (stateless JSON-RPC). Tools: `list_deals`, `get_deal`, `log_activity`, `create_deal`, `pipeline_risks`, `pipeline_summary`.
- **Dashboard.** A kanban board at `/` with a box to paste conversations and a "needs attention" panel.

## Two extractors

| Mode | When | How |
|---|---|---|
| Claude | `ANTHROPIC_API_KEY` is set | Anthropic Java SDK with structured outputs, so the reply always matches the `DealInsight` schema. Server-side fallback is on if the model declines. |
| Rules | No key, or the LLM call fails | Keyword and date rules. Fully offline and explainable. |

If the Claude call fails for any reason, the activity is still logged using the rules, and the note says so.

## Run it

Needs Java 21 and Maven.

```bash
mvn spring-boot:run
# open http://localhost:8080
```

With Claude:

```bash
export ANTHROPIC_API_KEY=your-key
mvn spring-boot:run
```

The model is set in `application.properties` (`dealpilot.ai.model`). The app starts with five sample deals (made-up companies) in an in-memory H2 database.

## Try it

```bash
curl -s -X POST localhost:8080/api/deals/2/activities \
  -H 'Content-Type: application/json' \
  -d '{"type":"EMAIL","text":"We went through the proposal. Procurement wants a 10% discount and legal will send the MSA redlines by Thursday."}'
```

The Kaveri Foods deal moves from PROPOSAL to NEGOTIATION, with a follow-up due on the coming Thursday.

## Connect it to Claude Code

```bash
claude mcp add --transport http dealpilot http://localhost:8080/mcp
```

Then ask things like "which deals need attention this week?" or "log this call note against Zenith Clinics: ...".

## API

| Method | Path | What |
|---|---|---|
| GET | `/api/deals?company=` | List deals |
| GET | `/api/deals/{id}` | One deal with its activity history |
| POST | `/api/deals` | Create a deal |
| POST | `/api/deals/{id}/activities` | Log a conversation and update the deal |
| GET | `/api/pipeline/risks` | Deals needing attention |
| GET | `/api/pipeline/summary` | Totals per stage |
| POST | `/mcp` | MCP endpoint |

## Tests

```bash
mvn test
```

Covers the rule extractor (stages, dates, risks), the no-backwards rule, and the MCP handshake, tool listing and tool calls.

## Layout

```
ai/        DealInsight schema, Claude extractor, rule extractor, router with fallback
domain/    Deal, Activity, Stage, repository
service/   Deal updates and pipeline risk logic
web/       REST API, errors, sample data
mcp/       MCP server (Streamable HTTP, stateless)
static/    Dashboard
```

## What I'd add next

- Gmail and calendar sync, so conversations arrive on their own
- Per-field confidence, with low-confidence changes sent for a quick human check
- Postgres and multi-user auth

## Working on it with an AI agent

`CLAUDE.md` has the build commands, layout and rules an agent should follow here, and GitHub Actions runs the tests on every push.

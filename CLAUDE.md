# DealPilot, notes for AI agents

Small AI CRM in Spring Boot 3.5 and Java 21. Read the README first for what it does.

## Build and test

- `mvn -q test` runs everything. Tests use the `test` profile, which turns Claude off and skips the seed data, so they never need an API key or the network.
- `mvn spring-boot:run` starts the app on port 8080 with five sample deals in H2.
- Run the tests before you call a change done. CI runs the same command on every push.

## Layout

- `domain/` JPA entities and the repository. `Stage` order matters: deals only move forward, except to `CLOSED_LOST`.
- `ai/` the two extractors. `ExtractorRouter` picks Claude when `ANTHROPIC_API_KEY` is set and falls back to `RuleBasedExtractor` on any failure. Both return a `DealInsight`.
- `service/` business rules. `DealService.decideStage` owns the "never move backwards" rule. `PipelineService` owns risk rules.
- `web/` REST API under `/api`. `mcp/` the MCP server at `POST /mcp`.

## Rules

- Keep the rules extractor working offline. Never make a test depend on a real model call.
- A new field on `DealInsight` needs a `@JsonPropertyDescription`, because the schema sent to the model is built from it.
- A new MCP tool goes in `McpTools` with an input schema, and needs a test through `POST /mcp`.
- Money is `BigDecimal`. Do not switch it to double.
- Never commit API keys or `.env` files. Config comes from environment variables.
- Seed data uses made-up companies and `.example` emails only.

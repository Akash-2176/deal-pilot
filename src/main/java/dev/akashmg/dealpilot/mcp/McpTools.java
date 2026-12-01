package dev.akashmg.dealpilot.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.akashmg.dealpilot.domain.ActivityType;
import dev.akashmg.dealpilot.service.DealService;
import dev.akashmg.dealpilot.service.PipelineService;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** The CRM actions exposed to MCP clients such as Claude Code or Claude Desktop. */
@Component
public class McpTools {

    record ToolDef(String name, String description, Map<String, Object> inputSchema, Function<JsonNode, Object> handler) {}

    private final Map<String, ToolDef> tools = new LinkedHashMap<>();
    private final ObjectMapper json;

    public McpTools(DealService deals, PipelineService pipeline, ObjectMapper json) {
        this.json = json;

        register("list_deals", "List deals in the pipeline, newest activity first. Optionally filter by company name.",
                schema(Map.of("company", prop("string", "Part of a company name to filter by")), List.of()),
                a -> deals.list(text(a, "company")));

        register("get_deal", "Get one deal with its full activity history and the reasoning behind each stage change.",
                schema(Map.of("deal_id", prop("integer", "The deal id")), List.of("deal_id")),
                a -> deals.get(a.path("deal_id").asLong()));

        register("log_activity",
                "Log an email thread, call note or meeting note against a deal. The text is read to update the "
                        + "deal's stage, next step and risks, and the update is returned.",
                schema(Map.of(
                        "deal_id", prop("integer", "The deal id"),
                        "type", Map.of("type", "string", "enum", List.of("EMAIL", "CALL_NOTE", "MEETING_NOTE"),
                                "description", "What kind of conversation this is"),
                        "text", prop("string", "The full email thread or notes")), List.of("deal_id", "type", "text")),
                a -> deals.ingest(a.path("deal_id").asLong(), ActivityType.valueOf(a.path("type").asText()),
                        a.path("text").asText()));

        register("create_deal", "Create a new deal at the LEAD stage.",
                schema(Map.of(
                        "company", prop("string", "Company name"),
                        "title", prop("string", "Short deal name"),
                        "contact_name", prop("string", "Main contact"),
                        "contact_email", prop("string", "Main contact's email"),
                        "amount", prop("number", "Expected deal value")), List.of("company", "title")),
                a -> deals.create(a.path("company").asText(), a.path("title").asText(), text(a, "contact_name"),
                        text(a, "contact_email"), null,
                        a.hasNonNull("amount") ? a.get("amount").decimalValue() : (BigDecimal) null));

        register("pipeline_risks",
                "List deals at risk: no recent activity, overdue or missing next steps, and risks raised in conversations.",
                schema(Map.of(), List.of()), a -> pipeline.risks());

        register("pipeline_summary", "Totals for the pipeline: open deals, open value and a count per stage.",
                schema(Map.of(), List.of()), a -> pipeline.summary());
    }

    List<Map<String, Object>> describe() {
        return tools.values().stream()
                .map(t -> Map.<String, Object>of("name", t.name(), "description", t.description(),
                        "inputSchema", t.inputSchema()))
                .toList();
    }

    /** Runs a tool and wraps the result in an MCP CallToolResult. Tool errors are returned, not thrown. */
    ObjectNode call(String name, JsonNode args) {
        ToolDef tool = tools.get(name);
        ObjectNode result = json.createObjectNode();
        if (tool == null) throw new IllegalArgumentException("Unknown tool: " + name);
        try {
            Object value = tool.handler().apply(args == null ? json.createObjectNode() : args);
            JsonNode node = json.valueToTree(value);
            result.putArray("content").addObject().put("type", "text").put("text", json.writeValueAsString(node));
            if (node.isObject()) result.set("structuredContent", node);
            else result.putObject("structuredContent").set("items", node);
            result.put("isError", false);
        } catch (Exception e) {
            result.putArray("content").addObject().put("type", "text").put("text", "Error: " + e.getMessage());
            result.put("isError", true);
        }
        return result;
    }

    private void register(String name, String description, Map<String, Object> schema, Function<JsonNode, Object> h) {
        tools.put(name, new ToolDef(name, description, schema, h));
    }

    private static Map<String, Object> schema(Map<String, Object> props, List<String> required) {
        return Map.of("type", "object", "properties", props, "required", required);
    }

    private static Map<String, Object> prop(String type, String description) {
        return Map.of("type", type, "description", description);
    }

    private static String text(JsonNode a, String field) {
        return a.hasNonNull(field) ? a.get(field).asText() : null;
    }
}

package dev.akashmg.dealpilot.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * A small, stateless MCP server over Streamable HTTP. Each POST carries one JSON-RPC
 * message and gets a JSON response. Connect it with:
 *   claude mcp add --transport http dealpilot http://localhost:8080/mcp
 */
@RestController
@RequestMapping("/mcp")
public class McpController {

    static final List<String> SUPPORTED_VERSIONS = List.of("2025-11-25", "2025-06-18", "2025-03-26");

    private final McpTools tools;
    private final ObjectMapper json;

    public McpController(McpTools tools, ObjectMapper json) {
        this.tools = tools;
        this.json = json;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> handle(@RequestBody JsonNode message) {
        if (message.isArray()) {
            return ResponseEntity.badRequest().body(error(null, -32600, "Batch requests are not supported"));
        }
        JsonNode id = message.get("id");
        String method = message.path("method").asText("");

        // Notifications and responses from the client carry no id and need no reply.
        if (id == null || id.isNull()) return ResponseEntity.status(HttpStatus.ACCEPTED).build();

        try {
            JsonNode params = message.path("params");
            JsonNode result = switch (method) {
                case "initialize" -> initialize(params);
                case "ping" -> json.createObjectNode();
                case "tools/list" -> json.valueToTree(Map.of("tools", tools.describe()));
                case "tools/call" -> tools.call(params.path("name").asText(), params.get("arguments"));
                default -> null;
            };
            if (result == null) return ResponseEntity.ok(error(id, -32601, "Method not found: " + method));
            ObjectNode response = json.createObjectNode().put("jsonrpc", "2.0");
            response.set("id", id);
            response.set("result", result);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.ok(error(id, -32602, e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.ok(error(id, -32603, "Internal error: " + e.getMessage()));
        }
    }

    /** This server keeps no session stream, so GET is not offered. */
    @GetMapping
    public ResponseEntity<Void> stream() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    private JsonNode initialize(JsonNode params) {
        String requested = params.path("protocolVersion").asText("");
        String version = SUPPORTED_VERSIONS.contains(requested) ? requested : SUPPORTED_VERSIONS.get(0);
        return json.valueToTree(Map.of(
                "protocolVersion", version,
                "capabilities", Map.of("tools", Map.of("listChanged", false)),
                "serverInfo", Map.of("name", "dealpilot", "version", "0.1.0"),
                "instructions", "CRM tools for a sales pipeline. Use log_activity to turn an email or call note "
                        + "into a deal update, and pipeline_risks to see which deals need attention."));
    }

    private ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode n = json.createObjectNode().put("jsonrpc", "2.0");
        n.set("id", id);
        n.putObject("error").put("code", code).put("message", message);
        return n;
    }
}

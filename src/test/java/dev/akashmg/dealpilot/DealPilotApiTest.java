package dev.akashmg.dealpilot;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DealPilotApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private long createDeal() throws Exception {
        String body = mvc.perform(post("/api/deals").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"Acme Retail\",\"title\":\"Store CRM\",\"amount\":50000}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    @Test
    void loggingAnEmailMovesTheDealAndRecordsWhy() throws Exception {
        long id = createDeal();
        mvc.perform(post("/api/deals/" + id + "/activities").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EMAIL\",\"text\":\"Loved the demo. Please send the proposal by Friday.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deal.stage").value("PROPOSAL"))
                .andExpect(jsonPath("$.stageChanged").value(true))
                .andExpect(jsonPath("$.activity.extractor").value("rules"))
                .andExpect(jsonPath("$.activity.reasoning", containsString("proposal")));

        // A later, weaker signal does not drag the deal back.
        mvc.perform(post("/api/deals/" + id + "/activities").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"CALL_NOTE\",\"text\":\"They asked for another demo for the finance team.\"}"))
                .andExpect(jsonPath("$.deal.stage").value("PROPOSAL"))
                .andExpect(jsonPath("$.activity.reasoning", containsString("don't move back")));

        mvc.perform(get("/api/deals/" + id))
                .andExpect(jsonPath("$.activities", hasSize(2)));
    }

    @Test
    void unknownDealIs404() throws Exception {
        mvc.perform(get("/api/deals/99999")).andExpect(status().isNotFound());
    }

    @Test
    void mcpHandshakeListAndCall() throws Exception {
        long id = createDeal();

        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},\"clientInfo\":{\"name\":\"test\",\"version\":\"1\"}}}"))
                .andExpect(jsonPath("$.result.protocolVersion").value("2025-06-18"))
                .andExpect(jsonPath("$.result.serverInfo.name").value("dealpilot"));

        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
                .andExpect(status().isAccepted());

        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}"))
                .andExpect(jsonPath("$.result.tools[*].name", hasItems("log_activity", "pipeline_risks", "get_deal")));

        String call = """
                {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"log_activity","arguments":
                {"deal_id":%d,"type":"CALL_NOTE","text":"Legal review of the MSA starts tomorrow. Security review pending."}}}
                """.formatted(id);
        String res = mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content(call))
                .andExpect(jsonPath("$.result.isError").value(false))
                .andReturn().getResponse().getContentAsString();
        JsonNode structured = json.readTree(res).at("/result/structuredContent");
        org.assertj.core.api.Assertions.assertThat(structured.at("/deal/stage").asText()).isEqualTo("NEGOTIATION");
        org.assertj.core.api.Assertions.assertThat(structured.at("/deal/risks").toString()).contains("Security review pending");

        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"get_deal\",\"arguments\":{\"deal_id\":424242}}}"))
                .andExpect(jsonPath("$.result.isError").value(true));

        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"nope\"}"))
                .andExpect(jsonPath("$.error.code").value(-32601));
    }
}

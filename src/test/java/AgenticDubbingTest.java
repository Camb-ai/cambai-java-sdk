import static org.junit.Assert.*;

import com.fasterxml.jackson.databind.JsonNode;
import core.ObjectMappers;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import org.junit.Test;
import resources.dub.requests.EndToEndDubbingRequestPayload;
import resources.dub.types.EndToEndDubbingRequestPayloadMode;
import types.OrchestratorPipelineCallResult;
import types.OrchestratorPipelineResult;
import types.TaskStatus;

public class AgenticDubbingTest {
    private EndToEndDubbingRequestPayload._FinalStage request() {
        return EndToEndDubbingRequestPayload.builder()
            .videoUrl("https://example.com/video.mp4")
            .sourceLanguage(1)
            .targetLanguages(Collections.singletonList(54));
    }

    @Test
    public void serializesExplicitAgenticFieldsAndRoundTrips() throws Exception {
        EndToEndDubbingRequestPayload payload = request()
            .mode(EndToEndDubbingRequestPayloadMode.AGENTIC)
            .prompt("Keep the tone formal.")
            .build();
        String json = ObjectMappers.JSON_MAPPER.writeValueAsString(payload);
        JsonNode body = ObjectMappers.JSON_MAPPER.readTree(json);
        assertEquals("agentic", body.get("mode").asText());
        assertEquals("Keep the tone formal.", body.get("prompt").asText());
        assertEquals(54, body.get("target_languages").get(0).asInt());
        assertEquals(payload, ObjectMappers.JSON_MAPPER.readValue(json, EndToEndDubbingRequestPayload.class));
        EndToEndDubbingRequestPayload copy = EndToEndDubbingRequestPayload.builder().from(payload).build();
        assertEquals(payload, copy);
        assertEquals(payload.hashCode(), copy.hashCode());
        assertNotEquals(payload, EndToEndDubbingRequestPayload.builder().from(payload)
            .mode(EndToEndDubbingRequestPayloadMode.STANDARD).build());
        assertNotEquals(payload, EndToEndDubbingRequestPayload.builder().from(payload)
            .prompt("Use a casual tone.").build());
    }

    @Test
    public void serializesExplicitStandardMode() throws Exception {
        JsonNode body = ObjectMappers.JSON_MAPPER.valueToTree(request()
            .mode(Optional.of(EndToEndDubbingRequestPayloadMode.STANDARD))
            .prompt(Optional.of("Ignored in standard mode."))
            .build());
        assertEquals("standard", body.get("mode").asText());
        assertEquals("Ignored in standard mode.", body.get("prompt").asText());
    }

    @Test
    public void omitsUnsetAndEmptyFields() throws Exception {
        EndToEndDubbingRequestPayload[] payloads = {
            request().build(),
            request().mode(Optional.empty()).prompt(Optional.empty()).build(),
            request().mode((EndToEndDubbingRequestPayloadMode) null).prompt((String) null).build(),
            ObjectMappers.JSON_MAPPER.readValue(
                "{\"video_url\":\"https://example.com/video.mp4\",\"source_language\":1,\"mode\":null,\"prompt\":null}",
                EndToEndDubbingRequestPayload.class)
        };
        for (EndToEndDubbingRequestPayload payload : payloads) {
            JsonNode body = ObjectMappers.JSON_MAPPER.valueToTree(payload);
            assertFalse(body.has("mode"));
            assertFalse(body.has("prompt"));
        }
    }

    @Test
    public void acceptsAgentTaskIdAndStructuredStatusMessages() throws Exception {
        OrchestratorPipelineCallResult created = ObjectMappers.JSON_MAPPER.readValue(
            "{\"task_id\":\"agent_example\"}", OrchestratorPipelineCallResult.class);
        assertEquals("agent_example", created.getTaskId().get());
        for (TaskStatus status : new TaskStatus[] {TaskStatus.PENDING, TaskStatus.ERROR, TaskStatus.SUCCESS}) {
            String json = "{\"status\":\"" + status + "\",\"run_id\":null,\"exception_reason\":null,"
                + "\"message\":{\"side\":\"agent\",\"detail\":\"stopped without output\","
                + "\"agent\":{\"runs\":[],\"agent\":{\"turnRunning\":false}}}}";
            OrchestratorPipelineResult result = ObjectMappers.JSON_MAPPER.readValue(json, OrchestratorPipelineResult.class);
            assertEquals(status, result.getStatus());
            assertFalse(result.getRunId().isPresent());
            Map<?, ?> message = (Map<?, ?>) result.getMessage().get().get();
            assertEquals("agent", message.get("side"));
            assertEquals("stopped without output", message.get("detail"));
            assertTrue(message.get("agent") instanceof Map);
            assertEquals(ObjectMappers.JSON_MAPPER.readTree(json).get("message"),
                ObjectMappers.JSON_MAPPER.valueToTree(result).get("message"));
        }
    }

    @Test
    public void preservesStandardStringMessageAndSuccessfulRunId() throws Exception {
        OrchestratorPipelineResult result = ObjectMappers.JSON_MAPPER.readValue(
            "{\"status\":\"SUCCESS\",\"run_id\":123,\"message\":\"done\"}", OrchestratorPipelineResult.class);
        assertEquals(Integer.valueOf(123), result.getRunId().get());
        assertEquals("done", result.getMessage().get().get());
    }
}

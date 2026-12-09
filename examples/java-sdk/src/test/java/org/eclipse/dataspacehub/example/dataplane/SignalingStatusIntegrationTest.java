package org.eclipse.dataspacehub.example.dataplane;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** HTTP status codes of the real SDK controllers for application-owned validation. */
@Tag("integration")
class SignalingStatusIntegrationTest {
    private static final String IDSA_HTTP = "https://w3id.org/idsa/v4.1/HTTP";

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("invalidInitialRequests")
    void prepareOrStart_invalidRequest_shouldReturn400WithoutPersistingFlow(String operation, String description,
                                                                           String profile, DataAddress address)
            throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            var id = "invalid-" + operation;
            var response = fixture.post(operation, message(id, profile, address), fixture.controlPlaneToken());
            assertEquals(400, response.statusCode(), response.body());
            assertTrue(fixture.plane.getById(id).failed(), "Rejected request must not create a flow");
            fixture.assertNoFurtherActivity();
        }
    }

    @Test
    void started_pullWithInvalidAddress_shouldReturn400AndKeepFlowPrepared() throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            var id = "pull-invalid-address";
            fixture.accept("prepare", id, PULL, null);
            var invalid = new DataAddress(IDSA_HTTP, "https://provider.example/data", List.of());
            var response = fixture.post(id + "/started", Map.of("messageId", "started", "dataAddress", invalid), null);
            assertEquals(400, response.statusCode(), response.body());
            assertEquals("PREPARED", fixture.plane.getById(id).orElseThrow().getState().name());
            fixture.assertNoFurtherActivity();
        }
    }

    @Test
    void start_backendUnavailable_shouldReturn500WithoutPersistingFlow() throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.backend.close();
            var response = fixture.post("start", message("backend-closed", PUSH, fixture.sink()),
                    fixture.controlPlaneToken());
            assertEquals(500, response.statusCode(), response.body());
            assertTrue(fixture.plane.getById("backend-closed").failed());
        }
    }

    static Stream<Arguments> invalidInitialRequests() {
        return Stream.of(
                Arguments.of("prepare", "unsupported profile", "unsupported", null),
                Arguments.of("start", "unsupported profile", "unsupported", null),
                Arguments.of("start", "pull with data address", PULL, address("https://provider.example/data", false)),
                Arguments.of("start", "push without data address", PUSH, null),
                Arguments.of("start", "push with foreign endpoint type", PUSH,
                        new DataAddress(IDSA_HTTP, "https://consumer.example/sink", List.of())),
                Arguments.of("start", "push with malformed endpoint", PUSH, address("http://[invalid", true)));
    }
}

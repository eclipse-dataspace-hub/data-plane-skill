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

/** HTTP status codes of the real SDK controllers for application-owned validation and the optional pull address. */
@Tag("integration")
class SignalingStatusIntegrationTest {
    private static final String IDSA_HTTP = "https://w3id.org/idsa/v4.1/HTTP";

    @Test
    void pullStartedWithoutAddressIsAcceptedThenTerminatedThroughErroredCallback() throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var id = "pull-without-address";
            h.accept("prepare", id, PULL, null);
            var response = h.post(id + "/started", Map.of("messageId", "started"), null);
            assertEquals(200, response.statusCode(), response.body());
            assertEquals("STARTED", h.plane.getById(id).orElseThrow().getState().name());
            assertNull(h.plane.getById(id).orElseThrow().getDataAddress());

            h.accepted.countDown();
            var outcome = take(h.outcomes);
            assertEquals(id, outcome.id());
            assertNull(outcome.notificationFailure());
            assertTrue(outcome.backendFailure().getMessage().contains("did not contain a data address"));
            var callback = take(h.callbacks);
            assertEquals("/transfers/" + id + "/dataflow/errored", callback.path());
            assertEquals("TERMINATED", callback.body().path("state").asText());
            assertTrue(callback.body().path("error").asText().contains("did not contain a data address"));
            assertEquals("TERMINATED", h.plane.getById(id).orElseThrow().getState().name());
            take(h.tokenRequests);
            h.backend.close();
            assertTrue(h.outcomes.isEmpty());
            assertTrue(h.callbacks.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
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

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("invalidInitialRequests")
    void invalidInitialRequestReturns400WithoutPersistingFlow(String operation, String description, String profile,
                                                              DataAddress address) throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var id = "invalid-" + operation;
            var response = h.post(operation, message(id, profile, address), authorization(h));
            assertEquals(400, response.statusCode(), response.body());
            assertTrue(h.plane.getById(id).failed(), "Rejected request must not create a flow");
            assertNoBackendWork(h);
        }
    }

    @Test
    void pullStartedWithInvalidAddressReturns400AndKeepsFlowPrepared() throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var id = "pull-invalid-address";
            h.accept("prepare", id, PULL, null);
            var invalid = new DataAddress(IDSA_HTTP, "https://provider.example/data", List.of());
            var response = h.post(id + "/started", Map.of("messageId", "started", "dataAddress", invalid), null);
            assertEquals(400, response.statusCode(), response.body());
            assertEquals("PREPARED", h.plane.getById(id).orElseThrow().getState().name());
            assertNoBackendWork(h);
        }
    }

    @Test
    void unavailableBackendRemainsServerError() throws Exception {
        try (var h = new SinglePlaneFixture()) {
            h.backend.close();
            var response = h.post("start", message("backend-closed", PUSH, h.sink()), authorization(h));
            assertEquals(500, response.statusCode(), response.body());
            assertTrue(h.plane.getById("backend-closed").failed());
        }
    }

    private static String authorization(SinglePlaneFixture h) throws Exception {
        return bearer(h.signingKey, claims("controlplane", "synthetic-dataplane", false));
    }

    private static void assertNoBackendWork(SinglePlaneFixture h) {
        h.accepted.countDown();
        h.backend.close();
        assertTrue(h.outcomes.isEmpty());
        assertTrue(h.callbacks.isEmpty());
        assertTrue(h.tokenRequests.isEmpty());
        assertTrue(h.fixtureFailures.isEmpty());
    }
}

package org.eclipse.dataspacehub.example.dataplane;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Transfers through the real SDK controllers in each role: the data plane transfers to or from its own stand-in
 * endpoints and reports the result to the test control plane.
 */
@Tag("integration")
class TransferIntegrationTest {

    @Nested
    class Push {
        @Test
        void transfer_push_shouldCompleteDataFlow() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("start", "push", PUSH, fixture.sink());

                assertFinished(fixture, "push", "COMPLETED", null);
            }
        }

        @Test
        void transfer_backendFailureDuringPush_shouldTerminateDataFlow() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("start", "push", PUSH, address(fixture.cpBase + "/failure", true));

                assertFinished(fixture, "push", "TERMINATED", "503");
            }
        }

        @Test
        void prepareAndStarted_pushConsumer_shouldAdvertiseSinkWithoutBackendJob() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                var body = fixture.accept("prepare", "push", PUSH, null);
                assertEquals(fixture.sink().endpoint(), body.path("dataAddress").path("endpoint").asText());

                started(fixture, "push", null);

                fixture.assertNoFurtherActivity();
            }
        }
    }

    @Nested
    class Pull {
        @Test
        void transfer_pull_shouldCompleteDataFlow() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("prepare", "pull", PULL, null);
                started(fixture, "pull", fixture.source());

                assertFinished(fixture, "pull", "COMPLETED", null);
            }
        }

        @Test
        void transfer_backendFailureDuringPull_shouldTerminateDataFlow() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("prepare", "pull", PULL, null);
                started(fixture, "pull", address(fixture.cpBase + "/failure", false));

                assertFinished(fixture, "pull", "TERMINATED", "503");
            }
        }

        @Test
        void transfer_startedWithoutAddress_shouldTerminateDataFlow() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("prepare", "pull", PULL, null);
                started(fixture, "pull", null);

                assertFinished(fixture, "pull", "TERMINATED", "did not contain a data address");
            }
        }

        @Test
        void start_pullProvider_shouldAdvertiseSourceWithoutBackendJob() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                var body = fixture.accept("start", "pull", PULL, null);

                assertEquals(fixture.source().endpoint(), body.path("dataAddress").path("endpoint").asText());
                fixture.assertNoFurtherActivity();
            }
        }
    }

    private static void started(SinglePlaneFixture fixture, String id, DataAddress address) throws Exception {
        var message = new HashMap<String, Object>(Map.of("messageId", "started-" + id));
        if (address != null) {
            message.put("dataAddress", address);
        }
        var response = fixture.post(id + "/started", message, null);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("STARTED", fixture.plane.getById(id).orElseThrow().getState().name());
    }

    /** Releases the backend work and asserts the terminal callback; {@code error} is null for a completed flow. */
    private static void assertFinished(SinglePlaneFixture fixture, String id, String state, String error)
            throws Exception {
        assertTrue(fixture.callbacks.isEmpty(), "Callbacks gated until the SDK has saved the accepted request");
        fixture.accepted.countDown();

        var outcome = take(fixture.outcomes);
        assertNull(outcome.notificationFailure());
        var callback = take(fixture.callbacks);
        assertEquals("/transfers/" + id + "/dataflow/" + (error == null ? "completed" : "errored"), callback.path());
        assertEquals(id, callback.body().path("dataFlowId").asText());
        assertEquals(state, callback.body().path("state").asText());
        if (error != null) {
            assertTrue(callback.body().path("error").asText().contains(error), callback.body().toString());
        }
        assertEquals(state, fixture.plane.getById(id).orElseThrow().getState().name());
        take(fixture.tokenRequests);
        fixture.assertNoFurtherActivity();
    }
}

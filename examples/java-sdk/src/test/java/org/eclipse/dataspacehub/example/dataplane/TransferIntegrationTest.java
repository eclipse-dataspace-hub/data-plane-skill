package org.eclipse.dataspacehub.example.dataplane;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.eclipse.dataspacehub.example.dataplane.fixtures.TwoPeerTransferFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.eclipse.dataspacehub.example.dataplane.fixtures.TwoPeerTransferFixture.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(45)
@Tag("integration")
class TransferIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    // Normative content from docs/stand-in-backend.md; compared as parsed JSON, not raw bytes.
    private static final JsonNode STAND_IN_BODY = JSON.createObjectNode()
            .put("source", "dps-stand-in-backend")
            .put("version", 1)
            .put("payload", "Synthetic stand-in payload");

    @Test
    void pushTransfersStandInBodyAndCompletesBothPeers() throws Exception {
        transfer(true, false);
    }

    @Test
    void pullTransfersStandInBodyAndCompletesBothPeers() throws Exception {
        transfer(false, false);
    }

    @Test
    void pushBackendFailureTerminatesRatherThanCompletingBothPeers() throws Exception {
        transfer(true, true);
    }

    @Test
    void pullBackendFailureTerminatesRatherThanCompletingBothPeers() throws Exception {
        transfer(false, true);
    }

    private void transfer(boolean push, boolean fail) throws Exception {
        try (var fixture = new TwoPeerTransferFixture()) {
            var id = (push ? "push" : "pull") + (fail ? "-failure" : "-success");
            var profile = push ? PUSH : PULL;
            fixture.correlate(id, push);
            var prepared = fixture.prepare(id, profile);
            var started = fixture.start(id, profile,
                    push ? (fail ? fixture.failureAddress(true) : fixture.address(prepared)) : null);
            var addressResponse = push ? prepared : started;
            var advertised = fixture.address(addressResponse);
            assertEquals(push ? fixture.consumer.backend.pushEndpoint().toString()
                            : fixture.provider.backend.pullEndpoint().toString(), advertised.endpoint());
            assertEquals(push ? "https://w3id.org/dspace-sig/profile/http-push" : "https://w3id.org/dspace-sig/profile/http-pull", advertised.endpointType());
            assertEquals(advertised, (push ? fixture.consumer : fixture.provider)
                    .plane.getById(id).orElseThrow().getDataAddress());
            assertTrue((push ? started : prepared).path("dataAddress").isNull()
                    || (push ? started : prepared).path("dataAddress").isMissingNode());
            fixture.started(id, !push && fail ? fixture.failureAddress(false) : advertised);
            if (!fail) {
                assertTrue(fixture.passive().observation.requestReached.await(10, TimeUnit.SECONDS),
                        "Real backend must reach the passive peer's real HTTP controller");
                assertTrue(fixture.passive().observation.received.isEmpty(),
                        "HTTP gate must prevent transfer completion before SDK start/started saves");
            }
            fixture.releaseAfterAcceptance();

            var outcome = take(fixture.active().outcomes);
            assertEquals(id, outcome.id());
            assertNull(outcome.notificationFailure(), "SDK terminal callback must succeed");
            var callback = take(fixture.callbacks);
            assertEquals(fixture.active().cpId, callback.controlplaneId());
            assertEquals(fail ? "errored" : "completed", callback.operation());
            assertEquals(200, callback.relayStatus());
            if (fail) {
                assertNotNull(outcome.backendFailure());
                assertTrue(outcome.backendFailure().getMessage().contains("503"));
                assertTrue(callback.body().path("error").asText().contains("503"));
                assertTrue(fixture.provider.observation.received.isEmpty());
                assertTrue(fixture.consumer.observation.received.isEmpty());
            } else {
                assertNull(outcome.backendFailure());
                var received = take(fixture.passive().observation.received);
                assertEquals(STAND_IN_BODY, JSON.readTree(received),
                        "Actual stand-in HTTP body, not merely a successful status");
                if (!push) {
                    var downloaded = take(fixture.consumer.downloaded);
                    assertEquals(STAND_IN_BODY, JSON.readTree(downloaded),
                            "Stand-in body received through EOF by the pull consumer");
                    assertTrue(fixture.consumer.downloaded.isEmpty(), "Exactly one downloaded response");
                }
                assertTrue(fixture.active().observation.received.isEmpty());
            }
            var terminal = fail ? "TERMINATED" : "COMPLETED";
            assertEquals(terminal, fixture.provider.plane.getById(id).orElseThrow().getState().name());
            assertEquals(terminal, fixture.consumer.plane.getById(id).orElseThrow().getState().name());
            assertEquals(fixture.active().cpId, take(fixture.tokenRequests).controlplaneId());
            fixture.provider.backend.close();
            fixture.consumer.backend.close();
            assertTrue(fixture.callbacks.isEmpty(), "Exactly one terminal callback/relay");
            assertTrue(fixture.tokenRequests.isEmpty(), "Exactly one OAuth client-credentials exchange");
            assertTrue(fixture.provider.outcomes.isEmpty());
            assertTrue(fixture.consumer.outcomes.isEmpty());
            fixture.assertHealthy();
        }
    }

    private static <T> T take(BlockingQueue<T> queue) throws InterruptedException {
        var value = queue.poll(15, TimeUnit.SECONDS);
        assertNotNull(value, "Timed out waiting for HTTP bytes/backend outcome/CP callback");
        return value;
    }
}

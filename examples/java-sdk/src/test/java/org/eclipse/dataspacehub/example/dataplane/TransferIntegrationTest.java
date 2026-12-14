/*
 *  Copyright (c) 2026 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

package org.eclipse.dataspacehub.example.dataplane;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture;
import org.eclipse.dataspacehub.example.dataplane.logic.OutcomeReporter;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.PULL;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.PUSH;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.address;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.take;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

                assertFinished(fixture, "push", null);
            }
        }

        @Test
        void transfer_backendFailureDuringPush_shouldReportError() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("start", "push", PUSH, address(fixture.cpBase + "/failure", true));

                assertFinished(fixture, "push", "503");
            }
        }

        @Test
        void transfer_terminatedBeforeBackendResult_shouldNotReportResult() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("start", "push", PUSH, fixture.sink());

                var response = fixture.post("push/terminate", Map.of("messageId", "terminate-push"),
                        fixture.controlPlaneToken());
                assertEquals(200, response.statusCode(), response.body());

                fixture.accepted.countDown();
                fixture.backend.close();
                // Depending on timing, the backend job is cancelled or its result is skipped; neither is reported.
                fixture.outcomes.clear();
                assertEquals("TERMINATED", fixture.plane.getById("push").orElseThrow().getState().name());
                fixture.assertNoFurtherActivity();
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

                assertFinished(fixture, "pull", null);
            }
        }

        @Test
        void transfer_backendFailureDuringPull_shouldReportError() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("prepare", "pull", PULL, null);
                started(fixture, "pull", address(fixture.cpBase + "/failure", false));

                assertFinished(fixture, "pull", "503");
            }
        }

        @Test
        void transfer_startedWithoutAddress_shouldReportError() throws Exception {
            try (var fixture = new SinglePlaneFixture()) {
                fixture.accept("prepare", "pull", PULL, null);
                started(fixture, "pull", null);

                assertFinished(fixture, "pull", "did not contain a data address");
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

    @Test
    void outcome_flowAlreadyTerminated_shouldNotBeReported() throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.accept("start", "pull", PULL, null);
            var response = fixture.post("pull/terminate", Map.of("messageId", "terminate-pull"),
                    fixture.controlPlaneToken());
            assertEquals(200, response.statusCode(), response.body());

            var reporter = new OutcomeReporter(fixture.plane);

            assertTrue(reporter.completed("pull").succeeded());
            assertTrue(reporter.errored("pull", new IllegalStateException("late failure")).succeeded());
            assertEquals("TERMINATED", fixture.plane.getById("pull").orElseThrow().getState().name());
            fixture.assertNoFurtherActivity();
        }
    }

    private static void started(SinglePlaneFixture fixture, String id, DataAddress address) throws Exception {
        var message = new HashMap<String, Object>(Map.of("messageId", "started-" + id));
        if (address != null) {
            message.put("dataAddress", address);
        }
        var response = fixture.post(id + "/started", message, fixture.controlPlaneToken());
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("STARTED", fixture.plane.getById(id).orElseThrow().getState().name());
    }

    /**
     * Releases the backend work and asserts the reported result; {@code error} is null for a completed flow. The state
     * after an error is not asserted: the SDK sets TERMINATED, which the specification does not prescribe (DPS-CB-006).
     */
    private static void assertFinished(SinglePlaneFixture fixture, String id, String error) throws Exception {
        assertTrue(fixture.callbacks.isEmpty(), "Callbacks gated until the SDK has saved the accepted request");
        fixture.accepted.countDown();

        var outcome = take(fixture.outcomes);
        assertNull(outcome.notificationFailure());
        var callback = take(fixture.callbacks);
        assertEquals("/transfers/" + id + "/dataflow/" + (error == null ? "completed" : "errored"), callback.path());
        assertEquals(id, callback.body().path("dataFlowId").asText());
        if (error == null) {
            assertEquals("COMPLETED", callback.body().path("state").asText());
            assertEquals("COMPLETED", fixture.plane.getById(id).orElseThrow().getState().name());
        } else {
            assertTrue(callback.body().path("error").asText().contains(error), callback.body().toString());
        }
        take(fixture.tokenRequests);
        fixture.assertNoFurtherActivity();
    }
}

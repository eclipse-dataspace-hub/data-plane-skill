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

package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.NO_STORED_FLOW;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.SINK;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.SOURCE;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.address;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertConflict;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertFailure;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertSuccess;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.flow;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.storedFlow;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class OnStartActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnStartAction action = new OnStartAction(backend, NO_STORED_FLOW);

    @Nested
    class Push {
        @Test
        void action_pushFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress() {
            var original = address(SINK.toString(), true);
            var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);

            assertSuccess(action.action(flow), flow);

            verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH, SINK));
            verifyNoMoreInteractions(backend);
            assertSame(original, flow.getDataAddress());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
        void action_pushFlowWithMissingOrInvalidAddress_shouldBeRejectedWithoutWork(String description, DataAddress address) {
            assertFailure(action.action(flow(HTTP_PUSH_ENDPOINT_TYPE, address)), "Missing or unsupported HTTP data address");
            verifyNoInteractions(backend);
        }

        @Test
        void action_pushFlowWithMalformedEndpoint_shouldBeRejectedWithoutWork() {
            assertFailure(action.action(flow(HTTP_PUSH_ENDPOINT_TYPE, address("http://[invalid", true))),
                    "Malformed data address endpoint");
            verifyNoInteractions(backend);
        }

        @Test
        void action_httpEndpointByDefault_shouldSubmitJob() {
            var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, address("http://receiver.example/data", true));

            assertSuccess(action.action(flow), flow);

            verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH,
                    URI.create("http://receiver.example/data")));
        }

        @Test
        void action_nonHttpsEndpointWithHttpsRequired_shouldBeRejectedWithoutWork() {
            var httpsOnly = new OnStartAction(backend, NO_STORED_FLOW, true);

            assertFailure(httpsOnly.action(flow(HTTP_PUSH_ENDPOINT_TYPE, address("http://receiver.example/data", true))),
                    InvalidRequest.HTTPS_REQUIRED);
            verifyNoInteractions(backend);
        }

        @Test
        void action_httpsEndpointWithHttpsRequired_shouldSubmitJob() {
            var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, address(SINK.toString(), true));

            assertSuccess(new OnStartAction(backend, NO_STORED_FLOW, true).action(flow), flow);

            verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH, SINK));
        }
    }

    @Nested
    class Pull {
        @Test
        void action_pullFlowWithoutAddress_shouldAdvertiseSourceAddress() {
            var flow = flow(HTTP_PULL_ENDPOINT_TYPE, null);
            when(backend.pullEndpoint()).thenReturn(SOURCE);

            assertSuccess(action.action(flow), flow);

            assertEquals(address(SOURCE.toString(), false), flow.getDataAddress());
            verify(backend).pullEndpoint();
            verifyNoMoreInteractions(backend);
        }

        @Test
        void action_pullFlowWithAddress_shouldBeRejectedWithoutWork() {
            assertFailure(action.action(flow(HTTP_PULL_ENDPOINT_TYPE, address(SOURCE.toString(), false))),
                    "A consumer-pull start message must not contain a data address");
            verifyNoInteractions(backend);
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"unsupported", "http-pull", "https://w3id.org/dspace-sig/profile/http-pull/"})
    void action_unsupportedProfile_shouldBeRejectedWithoutWork(String profile) {
        assertFailure(action.action(flow(profile, address(SINK.toString(), true))), "Invalid flow type: " + profile);
        verifyNoInteractions(backend);
    }

    @Test
    void action_existingFlow_shouldBeRejectedAsConflictWithoutWork() {
        var existing = new OnStartAction(backend, storedFlow(DataFlow.State.STARTED));

        assertConflict(existing.action(flow(HTTP_PUSH_ENDPOINT_TYPE, address(SINK.toString(), true))));
        verifyNoInteractions(backend);
    }
}

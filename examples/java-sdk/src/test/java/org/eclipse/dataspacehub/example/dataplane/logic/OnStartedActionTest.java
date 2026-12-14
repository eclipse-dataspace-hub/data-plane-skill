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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.util.List;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.SOURCE;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.address;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertConflict;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertFailure;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertSuccess;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.flow;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class OnStartedActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnStartedAction action = new OnStartedAction(backend);

    @Nested
    class Push {
        @ParameterizedTest(name = "{0}")
        @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
        void action_pushFlowWithAnyAddress_shouldSucceedWithoutValidationOrWork(String description, DataAddress original) {
            var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);

            assertSuccess(action.action(flow), flow);

            assertSame(original, flow.getDataAddress());
            verifyNoInteractions(backend);
        }
    }

    @Nested
    class Pull {
        @Test
        void action_pullFlowWithValidAddress_shouldSubmitOneJobAndPreserveAddress() {
            var original = new DataAddress(HTTP_PULL_ENDPOINT_TYPE, SOURCE.toString(), List.of(
                    new DataAddress.EndpointProperty("authorization", "Authorization", "synthetic-token")));
            var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);

            assertSuccess(action.action(flow), flow);

            verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL, SOURCE));
            verifyNoMoreInteractions(backend);
            assertSame(original, flow.getDataAddress());
        }

        @Test
        void action_pullFlowWithoutAddress_shouldSucceedAndSubmitFailure() {
            var flow = flow(HTTP_PULL_ENDPOINT_TYPE, null);

            assertSuccess(action.action(flow), flow);

            verify(backend).submitFailure(flow.getId(), OnStartedAction.MISSING_PULL_ADDRESS);
            verifyNoMoreInteractions(backend);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#suppliedInvalidAddresses")
        void action_pullFlowWithInvalidAddress_shouldBeRejectedWithoutWork(String description, DataAddress address) {
            assertFailure(action.action(flow(HTTP_PULL_ENDPOINT_TYPE, address)), "Missing or unsupported HTTP data address");
            verifyNoInteractions(backend);
        }

        @Test
        void action_pullFlowWithMalformedEndpoint_shouldBeRejectedWithoutWork() {
            assertFailure(action.action(flow(HTTP_PULL_ENDPOINT_TYPE, address("http://[invalid", false))),
                    "Malformed data address endpoint");
            verifyNoInteractions(backend);
        }

        @Test
        void action_httpEndpointByDefault_shouldSubmitJob() {
            var flow = flow(HTTP_PULL_ENDPOINT_TYPE, address("http://provider.example/data", false));

            assertSuccess(action.action(flow), flow);

            verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL,
                    URI.create("http://provider.example/data")));
        }

        @Test
        void action_nonHttpsEndpointWithHttpsRequired_shouldBeRejectedWithoutWork() {
            var httpsOnly = new OnStartedAction(backend, true);

            assertFailure(httpsOnly.action(flow(HTTP_PULL_ENDPOINT_TYPE, address("http://provider.example/data", false))),
                    InvalidRequest.HTTPS_REQUIRED);
            verifyNoInteractions(backend);
        }

        @Test
        void action_httpsEndpointWithHttpsRequired_shouldSubmitJob() {
            var flow = flow(HTTP_PULL_ENDPOINT_TYPE, address(SOURCE.toString(), false));

            assertSuccess(new OnStartedAction(backend, true).action(flow), flow);

            verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL, SOURCE));
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"unsupported", "http-pull", "https://w3id.org/dspace-sig/profile/http-push/"})
    void action_unsupportedProfile_shouldBeRejectedWithoutWork(String profile) {
        assertFailure(action.action(flow(profile, address(SOURCE.toString(), false))), "Invalid flow type: " + profile);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @EnumSource(value = DataFlow.State.class, names = {"COMPLETED", "TERMINATED"})
    void action_flowInFinalState_shouldBeRejectedAsConflictWithoutWork(DataFlow.State state) {
        assertConflict(action.action(flow(HTTP_PULL_ENDPOINT_TYPE, address(SOURCE.toString(), false), state)));
        verifyNoInteractions(backend);
    }
}

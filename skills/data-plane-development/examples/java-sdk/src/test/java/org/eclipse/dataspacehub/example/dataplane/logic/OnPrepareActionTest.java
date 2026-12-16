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

import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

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


class OnPrepareActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnPrepareAction action = new OnPrepareAction(backend, NO_STORED_FLOW);

    @Nested
    class Push {
        @Test
        void action_pushFlow_shouldAdvertiseSinkAddressWithoutSubmittingJob() {
            var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, null);
            when(backend.pushEndpoint()).thenReturn(SINK);

            assertSuccess(action.action(flow), flow);

            assertEquals(address(SINK.toString(), true), flow.getDataAddress());
            verify(backend).pushEndpoint();
            verifyNoMoreInteractions(backend);
        }
    }

    @Nested
    class Pull {
        @Test
        void action_pullFlow_shouldPreserveAddressWithoutWork() {
            var original = address(SOURCE.toString(), false);
            var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);

            assertSuccess(action.action(flow), flow);

            assertSame(original, flow.getDataAddress());
            verifyNoInteractions(backend);
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"unsupported", "http-push", "https://w3id.org/dspace-sig/profile/http-push/"})
    void action_unsupportedProfile_shouldBeRejectedWithoutWork(String profile) {
        assertFailure(action.action(flow(profile, null)), "Invalid flow type: " + profile);
        verifyNoInteractions(backend);
    }

    @Test
    void action_existingFlow_shouldBeRejectedAsConflictWithoutWork() {
        var existing = new OnPrepareAction(backend, storedFlow(DataFlow.State.TERMINATED));

        assertConflict(existing.action(flow(HTTP_PUSH_ENDPOINT_TYPE, null)));
        verifyNoInteractions(backend);
    }
}

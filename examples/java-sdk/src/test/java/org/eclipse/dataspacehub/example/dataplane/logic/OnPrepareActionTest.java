package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.*;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OnPrepareActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnPrepareAction action = new OnPrepareAction(backend);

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
    @ValueSource(strings = {"unsupported", "https://w3id.org/dspace-sig/profile/http-push/"})
    void action_unsupportedProfile_shouldBeRejectedWithoutWork(String profile) {
        assertFailure(action.action(flow(profile, null)), "Invalid flow type: " + profile);
        verifyNoInteractions(backend);
    }
}

package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.*;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OnPrepareActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnPrepareAction action = new OnPrepareAction(backend);

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-push", "push", "custom-PuSh"})
    void pushAdvertisesSinkAndReplacesAddressWithoutSubmitting(String profile) {
        var flow = flow(profile, address(SOURCE.toString(), true));
        var snapshot = Snapshot.of(flow);
        when(backend.pushEndpoint()).thenReturn(SINK);

        assertSuccess(action.action(flow), flow);

        assertEquals(new DataAddress(HTTP_PUSH_ENDPOINT_TYPE, SINK.toString(), List.of()), flow.getDataAddress());
        assertEquals("DataAddress", flow.getDataAddress().getType());
        snapshot.assertUnchanged(flow);
        verify(backend).pushEndpoint();
        verifyNoMoreInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-pull", "pull", "custom-PuLl"})
    void pullPreservesExistingAddressAndDoesNoWork(String profile) {
        var original = address(SOURCE.toString(), false);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);

        assertSuccess(action.action(flow), flow);

        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @Test
    void pullAllowsMissingAddressAndBackend() {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, null);
        var snapshot = Snapshot.of(flow);
        assertSuccess(new OnPrepareAction(null).action(flow), flow);
        assertNull(flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
    void pullDoesNotValidateAddressOrSubmit(String description, DataAddress original) {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
    void pushReplacesInvalidAddressWithoutSubmitting(String description, DataAddress original) {
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        when(backend.pushEndpoint()).thenReturn(SINK);
        assertSuccess(action.action(flow), flow);
        assertEquals(new DataAddress(HTTP_PUSH_ENDPOINT_TYPE, SINK.toString(), List.of()), flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verify(backend).pushEndpoint();
        verifyNoMoreInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"unsupported", "", "https://w3id.org/dspace-sig/profile/http-push/", "push-extra"})
    void unsupportedProfileFailsWithoutMutationOrWork(String profile) {
        var original = address(SOURCE.toString(),true);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);

        assertFailure(action.action(flow), "Invalid flow type: " + profile);

        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @Test
    void nullProfileIsRejectedWithoutWork() {
        var original = address(SOURCE.toString(),true);
        var flow = flow(null, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "Invalid flow type: null");
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @Test
    void sinkLookupExceptionPropagatesWithoutChangingFlow() {
        var original = address(SOURCE.toString(),true);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        var error = new IllegalStateException("sink unavailable");
        when(backend.pushEndpoint()).thenThrow(error);

        assertSame(error, assertThrows(IllegalStateException.class, () -> action.action(flow)));

        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verify(backend).pushEndpoint();
        verifyNoMoreInteractions(backend);
    }

    @Test
    void nullFlowThrowsWithoutBackendWork() {
        assertThrows(NullPointerException.class, () -> action.action(null));
        verifyNoInteractions(backend);
    }
}

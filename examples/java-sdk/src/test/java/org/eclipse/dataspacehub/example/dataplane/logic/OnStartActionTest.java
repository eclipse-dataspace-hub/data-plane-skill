package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.util.List;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.*;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OnStartActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnStartAction action = new OnStartAction(backend);

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-pull", "pull", "custom-PuLl"})
    void pullRejectsSuppliedAddressWithoutWork(String profile) {
        var original = address(SINK.toString(), false);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "A consumer-pull start message must not contain a data address");
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#suppliedInvalidAddresses")
    void pullRejectsAnySuppliedAddressWithoutWork(String description, DataAddress original) {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        assertFailure(action.action(flow), "A consumer-pull start message must not contain a data address");
        assertSame(original, flow.getDataAddress());
        verifyNoInteractions(backend);
    }

    @Test
    void pullAdvertisesSourceWhenAddressIsMissing() {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, null);
        var snapshot = Snapshot.of(flow);
        when(backend.pullEndpoint()).thenReturn(SOURCE);
        assertSuccess(action.action(flow), flow);
        assertEquals(new DataAddress(HTTP_PULL_ENDPOINT_TYPE, SOURCE.toString(), List.of()), flow.getDataAddress());
        assertEquals("DataAddress", flow.getDataAddress().getType());
        snapshot.assertUnchanged(flow);
        verify(backend).pullEndpoint();
        verifyNoMoreInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-push", "push", "custom-PuSh"})
    void pushSubmitsExactlyOneJobAndPreservesAddressIncludingAuthorization(String profile) {
        var original = address("https://receiver.example/sink?dataset=1#part", true);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);

        assertSuccess(action.action(flow), flow);

        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH,
                URI.create(original.endpoint())));
        verifyNoMoreInteractions(backend);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
    void pushRejectsInvalidAddressWithoutWork(String description, DataAddress original) {
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);

        assertFailure(action.action(flow), "Missing or unsupported HTTP data address");

        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://[invalid", "https://receiver.example/space here", "://invalid"})
    void pushReturnsMalformedUriFailureWithoutWork(String endpoint) {
        var original = address(endpoint, true);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertMalformedEndpoint(action.action(flow));
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"relative/path", "ftp://receiver.example/file"})
    void pushLeavesUriSchemeValidationToBackend(String endpoint) {
        var original = new DataAddress(HTTP_PUSH_ENDPOINT_TYPE, endpoint, null);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH, URI.create(endpoint)));
        verifyNoMoreInteractions(backend);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @Test
    void pushReturnsExactSubmissionExceptionWithoutMutation() {
        var original = address(SINK.toString(), true);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        var job = new BackendService.Job(flow.getId(), BackendService.Direction.PUSH, SINK);
        var error = new IllegalStateException("backend closed");
        doThrow(error).when(backend).submit(job);

        var result = action.action(flow);

        assertTrue(result.failed());
        assertSame(error, result.getException());
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verify(backend).submit(job);
        verifyNoMoreInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"unsupported", "", "https://w3id.org/dspace-sig/profile/http-pull/", "pull-extra"})
    void unsupportedProfileFailsWithoutMutationOrWork(String profile) {
        var original = address(SINK.toString(), true);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "Invalid flow type: " + profile);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @Test
    void nullProfileIsRejectedWithoutWork() {
        var original = address(SINK.toString(), true);
        var flow = flow(null, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "Invalid flow type: null");
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @Test
    void sourceLookupExceptionPropagatesWithoutChangingFlow() {
        DataAddress original = null;
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        var error = new IllegalStateException("source unavailable");
        when(backend.pullEndpoint()).thenThrow(error);
        assertSame(error, assertThrows(IllegalStateException.class, () -> action.action(flow)));
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verify(backend).pullEndpoint();
        verifyNoMoreInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://receiver.example/data", "HTTP://receiver.example/data", "ftp://receiver.example/data", "/relative"})
    void requiredHttpsRejectsOtherEndpointsWithoutWork(String endpoint) {
        var httpsOnly = new OnStartAction(backend, true);
        var original = address(endpoint, true);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(httpsOnly.action(flow), InvalidRequest.HTTPS_REQUIRED);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://receiver.example/data", "HTTPS://receiver.example/data"})
    void requiredHttpsAcceptsHttpsEndpoints(String endpoint) {
        var httpsOnly = new OnStartAction(backend, true);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, address(endpoint, true));
        assertSuccess(httpsOnly.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH,
                URI.create(endpoint)));
        verifyNoMoreInteractions(backend);
    }

    @Test
    void httpEndpointsAreAcceptedByDefault() {
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, address("http://receiver.example/data", true));
        assertSuccess(action.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PUSH,
                URI.create("http://receiver.example/data")));
    }

    @Test
    void constructorRejectsNullBackend() {
        assertThrows(NullPointerException.class, () -> new OnStartAction(null));
    }

    @Test
    void nullFlowThrowsWithoutBackendWork() {
        assertThrows(NullPointerException.class, () -> action.action(null));
        verifyNoInteractions(backend);
    }
}

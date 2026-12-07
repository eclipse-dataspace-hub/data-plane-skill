package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.*;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OnStartedActionTest {
    private final BackendService backend = mock(BackendService.class);
    private final OnStartedAction action = new OnStartedAction(backend);

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-push", "push", "custom-PuSh"})
    void pushPreservesAddressAndDoesNoWork(String profile) {
        var original = address(SINK.toString(), true);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
    void pushDoesNotValidateAddressOrSubmit(String description, DataAddress original) {
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-pull", "pull", "custom-PuLl"})
    void pullSubmitsExactlyOneJobAndPreservesAddressIncludingAuthorization(String profile) {
        var original = address("https://provider.example/source?dataset=1#part", false);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL,
                URI.create(original.endpoint())));
        verifyNoMoreInteractions(backend);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://w3id.org/dspace-sig/profile/http-pull", "pull", "custom-PuLl"})
    void pullWithoutAddressIsAcceptedAndBackendReportsFailure(String profile) {
        var flow = flow(profile, null);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        verify(backend).submitFailure(flow.getId(), OnStartedAction.MISSING_PULL_ADDRESS);
        verifyNoMoreInteractions(backend);
        assertNull(flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @Test
    void pullWithoutAddressReturnsExactFailureSubmissionException() {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, null);
        var error = new IllegalStateException("backend closed");
        doThrow(error).when(backend).submitFailure(flow.getId(), OnStartedAction.MISSING_PULL_ADDRESS);
        var result = action.action(flow);
        assertTrue(result.failed());
        assertSame(error, result.getException());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#suppliedInvalidAddresses")
    void pullRejectsInvalidAddressWithoutWork(String description, DataAddress original) {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "Missing or unsupported HTTP data address");
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://[invalid", "https://provider.example/space here", "://invalid"})
    void pullReturnsMalformedUriFailureWithoutWork(String endpoint) {
        var original = address(endpoint, false);
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertMalformedEndpoint(action.action(flow));
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"relative/path", "ftp://provider.example/file"})
    void pullLeavesUriSchemeValidationToBackend(String endpoint) {
        var original = new DataAddress(HTTP_PULL_ENDPOINT_TYPE, endpoint, null);
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL, URI.create(endpoint)));
        verifyNoMoreInteractions(backend);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @Test
    void pullReturnsExactSubmissionExceptionWithoutMutation() {
        var original = address(SOURCE.toString(), false);
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        var job = new BackendService.Job(flow.getId(), BackendService.Direction.PULL, SOURCE);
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
    @ValueSource(strings = {"unsupported", "", "https://w3id.org/dspace-sig/profile/http-push/", "push-extra"})
    void unsupportedProfileFailsWithoutMutationOrWork(String profile) {
        var original = address(SOURCE.toString(), true);
        var flow = flow(profile, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "Invalid flow type: " + profile);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @Test
    void nullProfileIsRejectedWithoutWork() {
        var original = address(SOURCE.toString(), true);
        var flow = flow(null, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(action.action(flow), "Invalid flow type: null");
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://receiver.example/data", "HTTP://receiver.example/data", "ftp://receiver.example/data", "/relative"})
    void requiredHttpsRejectsOtherEndpointsWithoutWork(String endpoint) {
        var httpsOnly = new OnStartedAction(backend, true);
        var original = address(endpoint, false);
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertFailure(httpsOnly.action(flow), InvalidRequest.HTTPS_REQUIRED);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
        verifyNoInteractions(backend);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://receiver.example/data", "HTTPS://receiver.example/data"})
    void requiredHttpsAcceptsHttpsEndpoints(String endpoint) {
        var httpsOnly = new OnStartedAction(backend, true);
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, address(endpoint, false));
        assertSuccess(httpsOnly.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL,
                URI.create(endpoint)));
        verifyNoMoreInteractions(backend);
    }

    @Test
    void httpEndpointsAreAcceptedByDefault() {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, address("http://receiver.example/data", false));
        assertSuccess(action.action(flow), flow);
        verify(backend).submit(new BackendService.Job(flow.getId(), BackendService.Direction.PULL,
                URI.create("http://receiver.example/data")));
    }

    @Test
    void constructorRejectsNullBackend() {
        assertThrows(NullPointerException.class, () -> new OnStartedAction(null));
    }

    @Test
    void nullFlowThrowsWithoutBackendWork() {
        assertThrows(NullPointerException.class, () -> action.action(null));
        verifyNoInteractions(backend);
    }
}

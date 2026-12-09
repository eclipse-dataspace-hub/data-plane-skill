package org.eclipse.dataspacehub.example.dataplane.logic;

import jakarta.ws.rs.BadRequestException;
import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.junit.jupiter.params.provider.Arguments;

import java.net.URI;
import java.util.List;
import java.util.stream.Stream;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ActionTestSupport {

    static final URI SOURCE = URI.create("https://backend.example/transfer/pull");
    static final URI SINK = URI.create("https://backend.example/transfer/push");

    private ActionTestSupport() {}

    static DataAddress address(String endpoint, boolean push) {
        return new DataAddress(push ? HTTP_PUSH_ENDPOINT_TYPE : HTTP_PULL_ENDPOINT_TYPE, endpoint, List.of());
    }

    static DataFlow flow(String profile, DataAddress address) {
        return DataFlow.newInstance().id("transfer-123").profile(profile).state(DataFlow.State.STARTED)
                .dataAddress(address).build();
    }

    static void assertSuccess(Result<DataFlow> result, DataFlow flow) {
        assertTrue(result.succeeded());
        assertSame(flow, result.getContent());
    }

    /** Asserts a failure that the SDK maps to HTTP 400. */
    static void assertFailure(Result<DataFlow> result, String message) {
        assertTrue(result.failed());
        assertInstanceOf(BadRequestException.class, result.getException(), "Invalid input must map to HTTP 400");
        assertEquals(message, result.getException().getMessage());
    }

    /** Addresses that fail validation with "Missing or unsupported HTTP data address"; types match push flows. */
    static Stream<Arguments> invalidAddresses() {
        return Stream.of(
                Arguments.of("missing address", null),
                Arguments.of("null endpoint", address(null, true)),
                Arguments.of("blank endpoint", address(" ", true)),
                Arguments.of("wrong type", new DataAddress("https://example.test/FTP", SINK.toString(), List.of())));
    }

    static Stream<Arguments> suppliedInvalidAddresses() {
        return invalidAddresses().filter(arguments -> arguments.get()[1] != null);
    }
}

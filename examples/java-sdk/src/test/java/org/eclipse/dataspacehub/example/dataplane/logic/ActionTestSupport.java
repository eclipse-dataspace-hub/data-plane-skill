package org.eclipse.dataspacehub.example.dataplane.logic;

import jakarta.ws.rs.BadRequestException;
import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.junit.jupiter.params.provider.Arguments;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ActionTestSupport {

    static final URI SOURCE = URI.create("https://backend.example/transfer/pull?dataset=1");
    static final URI SINK = URI.create("https://backend.example/transfer/push?dataset=1");

    private ActionTestSupport() {}

    static DataAddress address(String endpoint, boolean push) {
        return new DataAddress(push ? HTTP_PUSH_ENDPOINT_TYPE : HTTP_PULL_ENDPOINT_TYPE, endpoint, List.of(
                new DataAddress.EndpointProperty("authorization", "Authorization", "Bearer synthetic")));
    }

    static DataFlow flow(String profile, DataAddress address) {
        return flow(profile, address, DataFlow.State.STARTED);
    }

    static DataFlow flow(String profile, DataAddress address, DataFlow.State state) {
        return DataFlow.newInstance()
                .id("transfer-123").profile(profile).state(state)
                .datasetId("dataset-1").agreementId("agreement-1")
                .participantId("participant-1").counterPartyId("counterparty-1")
                .dataspaceContext("synthetic-context")
                .callbackAddress(URI.create("https://control.example/callback"))
                .suspensionReason("previous suspension").terminationReason("previous termination")
                .labels(new ArrayList<>(List.of("synthetic", "unit")))
                .metadata(new LinkedHashMap<>(Map.of("key", "value")))
                .controlplaneId("control-1").type(DataFlow.Type.CONSUMER)
                .dataAddress(address).build();
    }

    static void assertSuccess(Result<DataFlow> result, DataFlow flow) {
        assertTrue(result.succeeded());
        assertSame(flow, result.getContent());
    }

    static void assertFailure(Result<DataFlow> result, String message) {
        assertTrue(result.failed());
        assertInstanceOf(BadRequestException.class, result.getException(), "Invalid input must map to HTTP 400");
        assertEquals(message, result.getException().getMessage());
    }

    static void assertMalformedEndpoint(Result<DataFlow> result) {
        assertFailure(result, "Malformed data address endpoint");
        assertInstanceOf(IllegalArgumentException.class, result.getException().getCause());
    }

    static Stream<Arguments> invalidAddresses() {
        return Stream.of(
                Arguments.of("missing address", null),
                Arguments.of("null endpoint", new DataAddress(HTTP_PUSH_ENDPOINT_TYPE, null, List.of())),
                Arguments.of("empty endpoint", address("", true)),
                Arguments.of("blank endpoint", address(" \t\n", true)),
                Arguments.of("wrong type", new DataAddress("https://example.test/FTP", SINK.toString(), List.of())),
                Arguments.of("null type", new DataAddress(null, SINK.toString(), List.of())),
                Arguments.of("empty type", new DataAddress("", SINK.toString(), List.of())),
                Arguments.of("blank type", new DataAddress(" ", SINK.toString(), List.of())),
                Arguments.of("case-mismatched type", new DataAddress(HTTP_PUSH_ENDPOINT_TYPE.toUpperCase(), SINK.toString(), List.of())));
    }

    static Stream<Arguments> suppliedInvalidAddresses() {
        return invalidAddresses().filter(arguments -> arguments.get()[1] != null);
    }

    static Stream<Arguments> noOpFlows() {
        return Stream.of(HTTP_PUSH_ENDPOINT_TYPE, HTTP_PULL_ENDPOINT_TYPE, "unsupported", "", null).flatMap(profile ->
                Stream.of(DataFlow.State.values()).map(state -> Arguments.of(profile, state)));
    }

    record Snapshot(String id, DataFlow.State state, String profile, String datasetId,
                    String agreementId, String participantId, String counterPartyId,
                    String dataspaceContext, URI callbackAddress, String suspensionReason,
                    String terminationReason, List<String> labels, Map<String, Object> metadata,
                    String controlplaneId, DataFlow.Type type) {
        static Snapshot of(DataFlow flow) {
            return new Snapshot(flow.getId(), flow.getState(), flow.getProfile(), flow.getDatasetId(),
                    flow.getAgreementId(), flow.getParticipantId(), flow.getCounterPartyId(),
                    flow.getDataspaceContext(), flow.getCallbackAddress(), flow.getSuspensionReason(),
                    flow.getTerminationReason(), List.copyOf(flow.getLabels()), Map.copyOf(flow.getMetadata()),
                    flow.getControlplaneId(), flow.getType());
        }

        void assertUnchanged(DataFlow flow) {
            assertEquals(this, of(flow));
        }
    }
}

package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.*;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;

class OnCompletedActionTest {
    private final OnCompletedAction action = new OnCompletedAction();

    @ParameterizedTest
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#noOpFlows")
    void returnsSameFlowWithoutChangingAnyFieldsOrState(String profile, DataFlow.State state) {
        var original = address(SOURCE.toString(), true);
        var flow = flow(profile, original, state);
        var snapshot = Snapshot.of(flow);
        var labels = flow.getLabels();
        var metadata = flow.getMetadata();

        assertSuccess(action.action(flow), flow);

        snapshot.assertUnchanged(flow);
        assertSame(original, flow.getDataAddress());
        assertSame(labels, flow.getLabels());
        assertSame(metadata, flow.getMetadata());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport#invalidAddresses")
    void doesNotValidateOrReplaceAddress(String description, DataAddress original) {
        var flow = flow(HTTP_PULL_ENDPOINT_TYPE, original);
        var snapshot = Snapshot.of(flow);
        assertSuccess(action.action(flow), flow);
        assertSame(original, flow.getDataAddress());
        snapshot.assertUnchanged(flow);
    }

    @Test
    void nullFlowIsSuccessfulNullContent() {
        var result = action.action(null);
        assertTrue(result.succeeded());
        assertNull(result.getContent());
    }
}

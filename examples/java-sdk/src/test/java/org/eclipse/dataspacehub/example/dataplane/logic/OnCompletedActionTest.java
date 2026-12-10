package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.SINK;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.address;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertConflict;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertSuccess;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.flow;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;

class OnCompletedActionTest {
    private final OnCompletedAction action = new OnCompletedAction();

    @Test
    void action_startedFlow_shouldBeAccepted() {
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, address(SINK.toString(), true));

        assertSuccess(action.action(flow), flow);
    }

    @ParameterizedTest
    @EnumSource(value = DataFlow.State.class, names = {"COMPLETED", "TERMINATED"})
    void action_flowInFinalState_shouldBeRejectedAsConflict(DataFlow.State state) {
        assertConflict(action.action(flow(HTTP_PUSH_ENDPOINT_TYPE, address(SINK.toString(), true), state)));
    }
}

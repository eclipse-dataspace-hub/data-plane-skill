package org.eclipse.dataspacehub.example.dataplane.logic;

import org.junit.jupiter.api.Test;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.*;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.assertSame;

class OnTerminateActionTest {
    private final OnTerminateAction action = new OnTerminateAction();

    @Test
    void action_anyFlow_shouldReturnFlowUnchanged() {
        var original = address(SINK.toString(), true);
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, original);

        assertSuccess(action.action(flow), flow);

        assertSame(original, flow.getDataAddress());
    }
}

package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.SINK;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.address;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertConflict;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.assertSuccess;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.flow;
import static org.eclipse.dataspacehub.example.dataplane.logic.ActionTestSupport.storedFlow;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class OnTerminateActionTest {
    private final BackendService backend = mock(BackendService.class);

    @Test
    void action_startedFlow_shouldCancelBackendTransfer() {
        var flow = flow(HTTP_PUSH_ENDPOINT_TYPE, address(SINK.toString(), true));

        assertSuccess(new OnTerminateAction(backend, storedFlow(DataFlow.State.STARTED)).action(flow), flow);

        verify(backend).cancel(flow.getId());
        verifyNoMoreInteractions(backend);
    }

    @ParameterizedTest
    @EnumSource(value = DataFlow.State.class, names = {"COMPLETED", "TERMINATED"})
    void action_flowInFinalState_shouldBeRejectedAsConflictWithoutWork(DataFlow.State state) {
        var action = new OnTerminateAction(backend, storedFlow(state));

        assertConflict(action.action(flow(HTTP_PUSH_ENDPOINT_TYPE, address(SINK.toString(), true))));
        verifyNoInteractions(backend);
    }
}

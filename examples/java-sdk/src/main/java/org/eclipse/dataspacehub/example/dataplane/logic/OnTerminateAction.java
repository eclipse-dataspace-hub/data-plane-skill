package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataplane.logic.OnTerminate;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;

import java.util.Objects;

public class OnTerminateAction implements OnTerminate {
    private final BackendService backend;
    private final FlowStateLookup states;

    public OnTerminateAction(BackendService backend, FlowStateLookup states) {
        this.backend = Objects.requireNonNull(backend);
        this.states = Objects.requireNonNull(states);
    }

    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        // The SDK sets TERMINATED before calling this action, so the stored state is the one before termination.
        var stored = states.find(dataFlow.getId());
        if (stored.isPresent() && FlowStateLookup.isFinal(stored.get())) {
            return InvalidRequest.finalState(stored.get());
        }
        backend.cancel(dataFlow.getId());
        return Result.success(dataFlow);
    }
}

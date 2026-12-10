package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataplane.logic.OnCompleted;

public class OnCompletedAction implements OnCompleted {
    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        if (FlowStateLookup.isFinal(dataFlow.getState())) {
            return InvalidRequest.finalState(dataFlow.getState());
        }
        return Result.success(dataFlow);
    }
}

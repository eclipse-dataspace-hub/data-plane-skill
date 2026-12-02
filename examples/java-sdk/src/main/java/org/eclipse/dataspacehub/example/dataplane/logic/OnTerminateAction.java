package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataplane.logic.OnTerminate;

public class OnTerminateAction implements OnTerminate {
    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        return Result.success(dataFlow);
    }
}

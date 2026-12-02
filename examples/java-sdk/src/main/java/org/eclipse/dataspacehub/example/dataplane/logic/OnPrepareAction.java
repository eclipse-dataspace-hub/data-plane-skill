package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataplane.logic.OnPrepare;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;

import java.util.List;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;

public class OnPrepareAction implements OnPrepare {

    private final BackendService backend;

    public OnPrepareAction(BackendService backend) {
        this.backend = backend;
    }

    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        if (!InvalidRequest.hasSupportedProfile(dataFlow)) {
            return InvalidRequest.unsupportedProfile(dataFlow);
        }
        if (dataFlow.isPull()) {
            return Result.success(dataFlow);
        }

        dataFlow.setDataAddress(new DataAddress(HTTP_PUSH_ENDPOINT_TYPE,
                backend.pushEndpoint().toString(), List.of()));
        return Result.success(dataFlow);
    }
}

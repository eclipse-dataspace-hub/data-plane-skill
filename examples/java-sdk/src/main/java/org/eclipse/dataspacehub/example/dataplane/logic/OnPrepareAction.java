/*
 *  Copyright (c) 2026 Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Fraunhofer-Gesellschaft zur Förderung der angewandten Forschung e.V. - initial API and implementation
 *
 */

package org.eclipse.dataspacehub.example.dataplane.logic;

import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataplane.logic.OnPrepare;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;

import java.util.Objects;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;

public class OnPrepareAction implements OnPrepare {

    private final BackendService backend;
    private final FlowStateLookup states;

    public OnPrepareAction(BackendService backend, FlowStateLookup states) {
        this.backend = Objects.requireNonNull(backend);
        this.states = Objects.requireNonNull(states);
    }

    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        if (!InvalidRequest.hasSupportedProfile(dataFlow)) {
            return InvalidRequest.unsupportedProfile(dataFlow);
        }
        // The SDK would replace a stored flow. The specification leaves repeated prepare messages open (Q-05);
        // the example rejects them, which also keeps final states unchanged (DPS-STM-008).
        if (states.find(dataFlow.getId()).isPresent()) {
            return InvalidRequest.conflict("Data flow " + dataFlow.getId() + " already exists");
        }
        if (dataFlow.isPull()) {
            return Result.success(dataFlow);
        }

        dataFlow.setDataAddress(new DataAddress(HTTP_PUSH_ENDPOINT_TYPE,
                backend.pushEndpoint().toString(), null));
        return Result.success(dataFlow);
    }
}

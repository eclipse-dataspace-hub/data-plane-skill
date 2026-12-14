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

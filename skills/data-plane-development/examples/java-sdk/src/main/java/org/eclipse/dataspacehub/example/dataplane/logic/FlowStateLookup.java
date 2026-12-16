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

import org.eclipse.dataplane.Dataplane;
import org.eclipse.dataplane.domain.dataflow.DataFlow;
import org.eclipse.dataplane.exception.ResourceNotFoundException;

import java.util.Optional;
import java.util.function.Supplier;

/** Looks up the stored state of a data flow. */
@FunctionalInterface
public interface FlowStateLookup {

    /** Returns the stored state of the data flow, or an empty result if no flow with this ID is stored. */
    Optional<DataFlow.State> find(String dataFlowId);

    /**
     * Looks up states in the SDK's data flow store. The supplier allows creating actions before the {@link Dataplane}
     * that calls them is built.
     */
    static FlowStateLookup of(Supplier<Dataplane> dataplane) {
        return id -> {
            var result = dataplane.get().getById(id);
            if (result.succeeded()) {
                return Optional.of(result.getContent().getState());
            }
            if (result.getException() instanceof ResourceNotFoundException) {
                return Optional.empty();
            }
            throw new IllegalStateException("Data flow lookup failed for " + id, result.getException());
        };
    }

    /** Whether the state is final: a flow in COMPLETED or TERMINATED must not change its state (DPS-STM-008). */
    static boolean isFinal(DataFlow.State state) {
        return state == DataFlow.State.COMPLETED || state == DataFlow.State.TERMINATED;
    }
}

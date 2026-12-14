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
import org.eclipse.dataplane.domain.Result;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Reports backend results to the control plane through the SDK's {@code completed} and {@code errored} callbacks.
 *
 * <p>A flow that already reached a final state, for example because the control plane terminated it, is not reported,
 * since the SDK would otherwise change its state (DPS-STM-008). If the {@code completed} callback fails, the result is
 * reported as an error instead.
 */
public final class OutcomeReporter {
    private final Dataplane dataplane;
    private final FlowStateLookup states;
    private final System.Logger logger = System.getLogger(getClass().getName());

    public OutcomeReporter(Dataplane dataplane) {
        this.dataplane = Objects.requireNonNull(dataplane);
        this.states = FlowStateLookup.of(() -> dataplane);
    }

    /** Reports a completed transfer, or an error if the {@code completed} callback fails. */
    public Result<Void> completed(String id) {
        if (isFinal(id)) {
            return Result.success();
        }
        var result = attempt(() -> dataplane.notifyCompleted(id));
        if (result.succeeded()) {
            return result;
        }
        logger.log(System.Logger.Level.ERROR, "Completion callback failed for " + id, result.getException());
        if (restoreInterrupt(result.getException())) {
            return result;
        }
        return errored(id, result.getException());
    }

    /** Reports a failed transfer. */
    public Result<Void> errored(String id, Throwable failure) {
        if (isFinal(id)) {
            return Result.success();
        }
        var result = attempt(() -> dataplane.notifyErrored(id, failure));
        if (result.failed()) {
            restoreInterrupt(result.getException());
            logger.log(System.Logger.Level.ERROR, "Error callback failed for " + id, result.getException());
        }
        return result;
    }

    private boolean isFinal(String id) {
        var state = states.find(id);
        if (state.isPresent() && FlowStateLookup.isFinal(state.get())) {
            logger.log(System.Logger.Level.INFO, "Data flow " + id + " is already " + state.get()
                    + "; its backend result is not reported");
            return true;
        }
        return false;
    }

    private static Result<Void> attempt(Supplier<Result<Void>> callback) {
        try {
            return callback.get();
        } catch (RuntimeException failure) {
            return Result.failure(failure);
        }
    }

    private static boolean restoreInterrupt(Throwable failure) {
        // SDK Results may capture InterruptedException without restoring the thread flag.
        for (var cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof InterruptedException) {
                Thread.currentThread().interrupt();
                return true;
            }
        }
        return Thread.currentThread().isInterrupted();
    }
}

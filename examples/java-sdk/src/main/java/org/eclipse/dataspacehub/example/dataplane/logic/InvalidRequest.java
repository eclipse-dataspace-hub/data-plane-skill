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

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.core.Response;
import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;

import java.net.URI;

/**
 * Failures caused by invalid signaling input.
 *
 * <p>SDK 1.3.0's {@code ExceptionMapper} returns any JAX-RS {@code WebApplicationException} unchanged but maps every
 * other action failure to HTTP 500, and the mapper cannot be replaced or extended. Actions therefore use the JAX-RS
 * {@link BadRequestException} to signal HTTP 400 and a {@link ClientErrorException} with status 409 for requests that
 * conflict with a stored flow; other failures (e.g. an unavailable backend) remain HTTP 500.
 */
final class InvalidRequest {

    static final String HTTPS_REQUIRED = "Data address endpoint must use HTTPS";

    private InvalidRequest() {}

    static boolean isHttps(URI endpoint) {
        return "https".equalsIgnoreCase(endpoint.getScheme());
    }

    static Result<DataFlow> badRequest(String message) {
        return Result.failure(new BadRequestException(message));
    }

    static Result<DataFlow> badRequest(String message, Throwable cause) {
        return Result.failure(new BadRequestException(message, cause));
    }

    /**
     * Signals that the request conflicts with the stored flow, for example a start for an existing flow. The
     * specification requires a 4xx code but does not prescribe which one (Q-05); the example uses 409.
     */
    static Result<DataFlow> conflict(String message) {
        return Result.failure(new ClientErrorException(message, Response.Status.CONFLICT));
    }

    static Result<DataFlow> finalState(DataFlow.State state) {
        return conflict("Data flow is already " + state + " and cannot change its state");
    }

    static boolean hasSupportedProfile(DataFlow dataFlow) {
        return dataFlow.getProfile() != null && EndpointTypes.PROFILES.contains(dataFlow.getProfile());
    }

    static Result<DataFlow> unsupportedProfile(DataFlow dataFlow) {
        return badRequest("Invalid flow type: " + dataFlow.getProfile());
    }
}

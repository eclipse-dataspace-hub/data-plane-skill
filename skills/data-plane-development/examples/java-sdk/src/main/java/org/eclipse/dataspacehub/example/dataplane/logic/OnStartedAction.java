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
import org.eclipse.dataplane.logic.OnStarted;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;

import java.net.URI;
import java.util.Objects;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;

public class OnStartedAction implements OnStarted {
    static final String MISSING_PULL_ADDRESS = "Started notification for a pull transfer did not contain a data address";

    private final BackendService backend;
    private final boolean requireHttps;

    public OnStartedAction(BackendService backend) {
        this(backend, false);
    }

    /**
     * @param requireHttps whether the pull source must be an HTTPS endpoint (HTTP Transfer Profile)
     */
    public OnStartedAction(BackendService backend, boolean requireHttps) {
        this.backend = Objects.requireNonNull(backend);
        this.requireHttps = requireHttps;
    }

    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        if (FlowStateLookup.isFinal(dataFlow.getState())) {
            return InvalidRequest.finalState(dataFlow.getState());
        }
        if (!InvalidRequest.hasSupportedProfile(dataFlow)) {
            return InvalidRequest.unsupportedProfile(dataFlow);
        }
        if (dataFlow.isPush()) {
            return Result.success(dataFlow);
        }
        var address = dataFlow.getDataAddress();
        try {
            if (address == null) {
                // The address is optional in the notification, so the notification is accepted (STARTED, HTTP 200),
                // but there is nothing to fetch: the backend reports the transfer as failed afterwards.
                backend.submitFailure(dataFlow.getId(), MISSING_PULL_ADDRESS);
                return Result.success(dataFlow);
            }
            if (address.endpoint() == null || address.endpoint().isBlank()
                    || !HTTP_PULL_ENDPOINT_TYPE.equals(address.endpointType())) {
                return InvalidRequest.badRequest("Missing or unsupported HTTP data address");
            }
            URI endpoint;
            try {
                endpoint = URI.create(address.endpoint());
            } catch (IllegalArgumentException error) {
                return InvalidRequest.badRequest("Malformed data address endpoint", error);
            }
            if (requireHttps && !InvalidRequest.isHttps(endpoint)) {
                return InvalidRequest.badRequest(InvalidRequest.HTTPS_REQUIRED);
            }
            backend.submit(new BackendService.Job(dataFlow.getId(), BackendService.Direction.PULL, endpoint));
            return Result.success(dataFlow);
        } catch (RuntimeException error) {
            return Result.failure(error);
        }
    }
}

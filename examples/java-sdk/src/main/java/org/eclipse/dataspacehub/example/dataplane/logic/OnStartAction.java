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
import org.eclipse.dataplane.logic.OnStart;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;

import java.net.URI;
import java.util.Objects;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;

public class OnStartAction implements OnStart {
    private final BackendService backend;
    private final FlowStateLookup states;
    private final boolean requireHttps;

    public OnStartAction(BackendService backend, FlowStateLookup states) {
        this(backend, states, false);
    }

    /**
     * @param requireHttps whether the push destination must be an HTTPS endpoint (HTTP Transfer Profile)
     */
    public OnStartAction(BackendService backend, FlowStateLookup states, boolean requireHttps) {
        this.backend = Objects.requireNonNull(backend);
        this.states = Objects.requireNonNull(states);
        this.requireHttps = requireHttps;
    }

    @Override
    public Result<DataFlow> action(DataFlow dataFlow) {
        if (!InvalidRequest.hasSupportedProfile(dataFlow)) {
            return InvalidRequest.unsupportedProfile(dataFlow);
        }
        // The SDK would replace a stored flow; a start for an existing flow must be rejected (DPS-API-007).
        if (states.find(dataFlow.getId()).isPresent()) {
            return InvalidRequest.conflict("Data flow " + dataFlow.getId() + " already exists");
        }
        if (dataFlow.isPull()) {
            if (dataFlow.getDataAddress() != null) {
                return InvalidRequest.badRequest("A consumer-pull start message must not contain a data address");
            }
            dataFlow.setDataAddress(new DataAddress(HTTP_PULL_ENDPOINT_TYPE,
                    backend.pullEndpoint().toString(), null));
            return Result.success(dataFlow);
        }
        var address = dataFlow.getDataAddress();
        if (address == null || address.endpoint() == null || address.endpoint().isBlank()
                || !HTTP_PUSH_ENDPOINT_TYPE.equals(address.endpointType())) {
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
        try {
            backend.submit(new BackendService.Job(dataFlow.getId(), BackendService.Direction.PUSH, endpoint));
            return Result.success(dataFlow);
        } catch (RuntimeException error) {
            return Result.failure(error);
        }
    }
}

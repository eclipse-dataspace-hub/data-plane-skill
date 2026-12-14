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

import java.util.List;

public class EndpointTypes {

    public static final String HTTP_PUSH_ENDPOINT_TYPE = "https://w3id.org/dspace-sig/profile/http-push";
    public static final String HTTP_PULL_ENDPOINT_TYPE = "https://w3id.org/dspace-sig/profile/http-pull";

    /** The {@code profile} values the example advertises and accepts; the HTTP profile uses the same values. */
    public static final List<String> PROFILES = List.of(HTTP_PUSH_ENDPOINT_TYPE, HTTP_PULL_ENDPOINT_TYPE);

    private EndpointTypes() {}

}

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

package org.eclipse.dataspacehub.example.dataplane.config;

import java.net.URI;

/**
 * Whether received DataAddresses must use HTTPS endpoints, as the HTTP Transfer Profile requires.
 *
 * <p>Disabled by default so that local development and the pinned TCK, which uses plain-HTTP addresses, work without
 * certificates. Enable it outside local development.
 */
public final class HttpsRequirement {

    public static final String TRANSFER_REQUIRE_HTTPS_KEY = "dataplane.transfer.require-https";

    private HttpsRequirement() {}

    public static boolean from(ConfigProvider config, String transferUrl) {
        var value = config.getOrDefault(TRANSFER_REQUIRE_HTTPS_KEY, "false").trim();
        if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw new IllegalArgumentException(TRANSFER_REQUIRE_HTTPS_KEY + " must be true or false, was: " + value);
        }
        var required = Boolean.parseBoolean(value);
        if (required && !"https".equalsIgnoreCase(URI.create(transferUrl).getScheme())) {
            throw new IllegalArgumentException(TRANSFER_REQUIRE_HTTPS_KEY + " requires an HTTPS transfer URL"
                    + " (dataplane.transfer.url or dataplane.url), was: " + transferUrl);
        }
        return required;
    }
}

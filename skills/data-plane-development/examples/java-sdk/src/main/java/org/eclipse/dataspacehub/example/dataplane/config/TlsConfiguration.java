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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Optional TLS for the data plane's HTTP server (signaling and stand-in transfer endpoints).
 *
 * <p>Without {@value #TLS_KEYSTORE_PATH_KEY}, the server uses plain HTTP. Trust for outgoing HTTPS requests (transfers,
 * callbacks, OAuth) is not configured here; it uses the JVM's default truststore, which can be replaced with the
 * standard {@code javax.net.ssl.trustStore} system properties.
 */
public record TlsConfiguration(Path keystorePath, String keystorePassword, String keystoreType) {

    public static final String TLS_KEYSTORE_PATH_KEY = "dataplane.tls.keystore.path";
    public static final String TLS_KEYSTORE_PASSWORD_KEY = "dataplane.tls.keystore.password";
    public static final String TLS_KEYSTORE_TYPE_KEY = "dataplane.tls.keystore.type";
    private static final String DEFAULT_KEYSTORE_TYPE = "PKCS12";

    public static Optional<TlsConfiguration> from(ConfigProvider config) {
        var path = config.get(TLS_KEYSTORE_PATH_KEY);
        if (path == null || path.isBlank()) {
            return Optional.empty();
        }
        var keystore = Path.of(path);
        if (!Files.isReadable(keystore)) {
            throw new IllegalArgumentException("TLS keystore " + TLS_KEYSTORE_PATH_KEY + " is not a readable file: " + path);
        }
        var password = config.get(TLS_KEYSTORE_PASSWORD_KEY);
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("TLS requires " + TLS_KEYSTORE_PASSWORD_KEY + " when " + TLS_KEYSTORE_PATH_KEY + " is set");
        }
        var type = config.getOrDefault(TLS_KEYSTORE_TYPE_KEY, DEFAULT_KEYSTORE_TYPE);
        return Optional.of(new TlsConfiguration(keystore, password, type));
    }

    @Override
    public String toString() {
        return "TlsConfiguration[keystorePath=" + keystorePath + ", keystoreType=" + keystoreType + "]";
    }
}

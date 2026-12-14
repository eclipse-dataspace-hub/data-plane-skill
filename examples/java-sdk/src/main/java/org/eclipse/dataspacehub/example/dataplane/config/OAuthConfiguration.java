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

import org.eclipse.dataplane.domain.registration.AuthorizationProfile;

import java.net.URI;
import java.util.Locale;

public record OAuthConfiguration(String jwksUri, String issuer, AuthorizationProfile authorizationProfile) {

    public static final String OAUTH2_JWKS_URI_KEY = "dataplane.oauth2.jwks.uri";
    public static final String OAUTH2_ISSUER_KEY = "dataplane.oauth2.issuer";
    public static final String OAUTH2_TOKEN_ENDPOINT_KEY = "dataplane.oauth2.token.endpoint";
    public static final String OAUTH2_CLIENT_ID_KEY = "dataplane.oauth2.client.id";
    public static final String OAUTH2_CLIENT_SECRET_KEY = "dataplane.oauth2.client.secret";
    public static final String OAUTH2_ADVERTISED_JWKS_URI_KEY = "dataplane.oauth2.advertised.jwks.uri";

    public static OAuthConfiguration from(ConfigProvider config) {
        var inboundJwks = endpoint(config, OAUTH2_JWKS_URI_KEY);
        var issuer = required(config, OAUTH2_ISSUER_KEY);
        var tokenEndpoint = endpoint(config, OAUTH2_TOKEN_ENDPOINT_KEY);
        var clientId = required(config, OAUTH2_CLIENT_ID_KEY);
        var clientSecret = required(config, OAUTH2_CLIENT_SECRET_KEY);
        var advertisedJwks = endpoint(config, OAUTH2_ADVERTISED_JWKS_URI_KEY);

        // The advertised profile tells control planes how to authenticate towards this data plane;
        // it is not used for outbound callbacks.
        var profile = new AuthorizationProfile("oauth2_client_credentials")
                .withAttribute("tokenEndpoint", tokenEndpoint)
                .withAttribute("clientId", clientId)
                .withAttribute("clientSecret", clientSecret)
                .withAttribute("jwksUri", advertisedJwks);
        return new OAuthConfiguration(inboundJwks, issuer, profile);
    }

    private static String required(ConfigProvider config, String key) {
        var value = config.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("OAuth authorization requires " + key + " ("
                    + key.toUpperCase(Locale.ROOT).replace('.', '_') + ")");
        }
        return value;
    }

    private static String endpoint(ConfigProvider config, String key) {
        var value = required(config, key);
        try {
            var uri = URI.create(value);
            var host = uri.getHost();
            var loopback = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)
                    || "[::1]".equals(host) || "::1".equals(host);
            var secure = "https".equalsIgnoreCase(uri.getScheme());
            var localHttp = "http".equalsIgnoreCase(uri.getScheme()) && loopback;
            if (host == null || uri.getUserInfo() != null || uri.getFragment() != null
                    || !(secure || localHttp)) {
                throw new IllegalArgumentException();
            }
            if (localHttp) {
                System.getLogger(OAuthConfiguration.class.getName()).log(System.Logger.Level.WARNING,
                        key + " uses development-only loopback HTTP; use HTTPS outside local tests");
            }
            return value;
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException("Invalid OAuth endpoint for " + key
                    + ": require an absolute HTTPS URL without user info or fragment"
                    + " (HTTP allowed only for localhost, 127.0.0.1 or ::1)");
        }
    }
}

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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.eclipse.dataspacehub.example.dataplane.config.HttpsRequirement.TRANSFER_REQUIRE_HTTPS_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_ADVERTISED_JWKS_URI_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_CLIENT_ID_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_CLIENT_SECRET_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_ISSUER_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_JWKS_URI_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_TOKEN_ENDPOINT_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.TlsConfiguration.TLS_KEYSTORE_PASSWORD_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.TlsConfiguration.TLS_KEYSTORE_PATH_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


class ConfigurationTest {

    private static ConfigProvider config(Map<String, String> values) {
        return new ConfigProvider() {
            @Override
            public String get(String key) {
                return values.get(key);
            }
        };
    }

    @Nested
    class OAuth {
        private final Map<String, String> values = new HashMap<>(Map.of(
                OAUTH2_JWKS_URI_KEY, "https://identity.example.test/jwks",
                OAUTH2_TOKEN_ENDPOINT_KEY, "https://identity.example.test/token",
                OAUTH2_CLIENT_ID_KEY, "synthetic-client",
                OAUTH2_CLIENT_SECRET_KEY, "synthetic-secret",
                OAUTH2_ADVERTISED_JWKS_URI_KEY, "https://dataplane.example.test/jwks",
                OAUTH2_ISSUER_KEY, "https://identity.example.test"));

        @Test
        void from_completeConfiguration_shouldBuildAdvertisedProfile() {
            var oauth = OAuthConfiguration.from(config(values));

            assertEquals("https://identity.example.test/jwks", oauth.jwksUri());
            assertEquals("https://identity.example.test", oauth.issuer());
            var profile = oauth.authorizationProfile();
            assertEquals("oauth2_client_credentials", profile.getType());
            assertEquals("https://identity.example.test/token", profile.stringAttribute("tokenEndpoint"));
            assertEquals("synthetic-client", profile.stringAttribute("clientId"));
            assertEquals("synthetic-secret", profile.stringAttribute("clientSecret"));
            assertEquals("https://dataplane.example.test/jwks", profile.stringAttribute("jwksUri"));
        }

        @ParameterizedTest
        @ValueSource(strings = {OAUTH2_JWKS_URI_KEY, OAUTH2_TOKEN_ENDPOINT_KEY, OAUTH2_CLIENT_ID_KEY,
                OAUTH2_CLIENT_SECRET_KEY, OAUTH2_ADVERTISED_JWKS_URI_KEY, OAUTH2_ISSUER_KEY})
        void from_missingValue_shouldFailNamingKey(String key) {
            values.remove(key);
            assertFailureNaming(key);
        }

        @Test
        void from_blankValue_shouldFailNamingKey() {
            values.put(OAUTH2_CLIENT_SECRET_KEY, " ");
            assertFailureNaming(OAUTH2_CLIENT_SECRET_KEY);
        }

        @ParameterizedTest
        @ValueSource(strings = {"not a URI", "ftp://identity.example.test/token", "http://identity.example.test/token",
                "https://user@identity.example.test/token", "https://identity.example.test/token#fragment"})
        void from_invalidEndpoint_shouldFailNamingKey(String endpoint) {
            values.put(OAUTH2_TOKEN_ENDPOINT_KEY, endpoint);
            assertFailureNaming(OAUTH2_TOKEN_ENDPOINT_KEY);
        }

        @ParameterizedTest
        @ValueSource(strings = {"https://identity.example.test:8443/oauth", "http://localhost:8080/oauth"})
        void from_httpsOrLoopbackHttpEndpoint_shouldBeAccepted(String endpoint) {
            values.put(OAUTH2_TOKEN_ENDPOINT_KEY, endpoint);
            assertEquals(endpoint, OAuthConfiguration.from(config(values)).authorizationProfile()
                    .stringAttribute("tokenEndpoint"));
        }

        private void assertFailureNaming(String key) {
            var failure = assertThrows(IllegalArgumentException.class, () -> OAuthConfiguration.from(config(values)));
            assertTrue(failure.getMessage().contains(key), failure.getMessage());
        }
    }

    @Nested
    class Tls {
        @TempDir
        Path tempDir;

        @Test
        void from_noKeystore_shouldDisableTls() {
            assertTrue(TlsConfiguration.from(config(Map.of())).isEmpty());
        }

        @Test
        void from_missingKeystorePassword_shouldFail() throws Exception {
            var keystore = Files.createFile(tempDir.resolve("dataplane.p12"));
            var failure = assertThrows(IllegalArgumentException.class, () -> TlsConfiguration.from(config(Map.of(
                    TLS_KEYSTORE_PATH_KEY, keystore.toString()))));
            assertTrue(failure.getMessage().contains(TLS_KEYSTORE_PASSWORD_KEY));
        }

        @Test
        void from_unreadableKeystore_shouldFail() {
            var failure = assertThrows(IllegalArgumentException.class, () -> TlsConfiguration.from(config(Map.of(
                    TLS_KEYSTORE_PATH_KEY, tempDir.resolve("missing.p12").toString(),
                    TLS_KEYSTORE_PASSWORD_KEY, "synthetic-password"))));
            assertTrue(failure.getMessage().contains(TLS_KEYSTORE_PATH_KEY));
        }

        @Test
        void toString_configuredKeystore_shouldNotExposePassword() throws Exception {
            var keystore = Files.createFile(tempDir.resolve("dataplane.p12"));
            var tls = TlsConfiguration.from(config(Map.of(TLS_KEYSTORE_PATH_KEY, keystore.toString(),
                    TLS_KEYSTORE_PASSWORD_KEY, "synthetic-password"))).orElseThrow();
            assertEquals("PKCS12", tls.keystoreType());
            assertFalse(tls.toString().contains("synthetic-password"));
        }
    }

    @Nested
    class Https {
        @Test
        void from_notConfigured_shouldBeDisabled() {
            assertFalse(HttpsRequirement.from(config(Map.of()), "http://localhost:8888/api"));
        }

        @Test
        void from_enabled_shouldRequireHttpsTransferUrl() {
            var values = Map.of(TRANSFER_REQUIRE_HTTPS_KEY, "true");
            assertTrue(HttpsRequirement.from(config(values), "https://dataplane.example/api"));
            var failure = assertThrows(IllegalArgumentException.class,
                    () -> HttpsRequirement.from(config(values), "http://dataplane.example/api"));
            assertTrue(failure.getMessage().contains(TRANSFER_REQUIRE_HTTPS_KEY));
        }

        @Test
        void from_nonBooleanValue_shouldFail() {
            assertThrows(IllegalArgumentException.class, () -> HttpsRequirement.from(
                    config(Map.of(TRANSFER_REQUIRE_HTTPS_KEY, "yes")), "https://dataplane.example/api"));
        }
    }
}

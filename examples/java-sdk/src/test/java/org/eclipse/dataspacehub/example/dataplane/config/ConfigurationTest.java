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
        private static final String TOKEN_ENDPOINT = "dataplane.oauth2.token.endpoint";
        private final Map<String, String> values = new HashMap<>(Map.of(
                "dataplane.oauth2.jwks.uri", "https://identity.example.test/jwks",
                TOKEN_ENDPOINT, "https://identity.example.test/token",
                "dataplane.oauth2.client.id", "synthetic-client",
                "dataplane.oauth2.client.secret", "synthetic-secret",
                "dataplane.oauth2.advertised.jwks.uri", "https://dataplane.example.test/jwks"));

        @Test
        void from_completeConfiguration_shouldBuildAdvertisedProfile() {
            var oauth = OAuthConfiguration.from(config(values));

            assertEquals("https://identity.example.test/jwks", oauth.jwksUri());
            var profile = oauth.authorizationProfile();
            assertEquals("oauth2_client_credentials", profile.getType());
            assertEquals("https://identity.example.test/token", profile.stringAttribute("tokenEndpoint"));
            assertEquals("synthetic-client", profile.stringAttribute("clientId"));
            assertEquals("synthetic-secret", profile.stringAttribute("clientSecret"));
            assertEquals("https://dataplane.example.test/jwks", profile.stringAttribute("jwksUri"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"dataplane.oauth2.jwks.uri", TOKEN_ENDPOINT, "dataplane.oauth2.client.id",
                "dataplane.oauth2.client.secret", "dataplane.oauth2.advertised.jwks.uri"})
        void from_missingValue_shouldFailNamingKey(String key) {
            values.remove(key);
            assertFailureNaming(key);
        }

        @Test
        void from_blankValue_shouldFailNamingKey() {
            values.put("dataplane.oauth2.client.secret", " ");
            assertFailureNaming("dataplane.oauth2.client.secret");
        }

        @ParameterizedTest
        @ValueSource(strings = {"not a URI", "ftp://identity.example.test/token", "http://identity.example.test/token",
                "https://user@identity.example.test/token", "https://identity.example.test/token#fragment"})
        void from_invalidEndpoint_shouldFailNamingKey(String endpoint) {
            values.put(TOKEN_ENDPOINT, endpoint);
            assertFailureNaming(TOKEN_ENDPOINT);
        }

        @ParameterizedTest
        @ValueSource(strings = {"https://identity.example.test:8443/oauth", "http://localhost:8080/oauth"})
        void from_httpsOrLoopbackHttpEndpoint_shouldBeAccepted(String endpoint) {
            values.put(TOKEN_ENDPOINT, endpoint);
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
                    TlsConfiguration.KEYSTORE_PATH, keystore.toString()))));
            assertTrue(failure.getMessage().contains(TlsConfiguration.KEYSTORE_PASSWORD));
        }

        @Test
        void from_unreadableKeystore_shouldFail() {
            var failure = assertThrows(IllegalArgumentException.class, () -> TlsConfiguration.from(config(Map.of(
                    TlsConfiguration.KEYSTORE_PATH, tempDir.resolve("missing.p12").toString(),
                    TlsConfiguration.KEYSTORE_PASSWORD, "synthetic-password"))));
            assertTrue(failure.getMessage().contains(TlsConfiguration.KEYSTORE_PATH));
        }

        @Test
        void toString_configuredKeystore_shouldNotExposePassword() throws Exception {
            var keystore = Files.createFile(tempDir.resolve("dataplane.p12"));
            var tls = TlsConfiguration.from(config(Map.of(TlsConfiguration.KEYSTORE_PATH, keystore.toString(),
                    TlsConfiguration.KEYSTORE_PASSWORD, "synthetic-password"))).orElseThrow();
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
            var values = Map.of(HttpsRequirement.REQUIRE_HTTPS, "true");
            assertTrue(HttpsRequirement.from(config(values), "https://dataplane.example/api"));
            var failure = assertThrows(IllegalArgumentException.class,
                    () -> HttpsRequirement.from(config(values), "http://dataplane.example/api"));
            assertTrue(failure.getMessage().contains(HttpsRequirement.REQUIRE_HTTPS));
        }

        @Test
        void from_nonBooleanValue_shouldFail() {
            assertThrows(IllegalArgumentException.class, () -> HttpsRequirement.from(
                    config(Map.of(HttpsRequirement.REQUIRE_HTTPS, "yes")), "https://dataplane.example/api"));
        }
    }
}

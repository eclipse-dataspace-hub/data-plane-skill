package org.eclipse.dataspacehub.example.dataplane;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import org.eclipse.dataplane.domain.dataflow.DataFlowPrepareMessage;
import org.eclipse.dataplane.domain.dataflow.DataFlowStartMessage;
import org.eclipse.dataplane.exception.ControlPlaneNotRegistered;
import org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration;
import org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** Network integration evidence for supported SDK claims, not full OAuth profile conformance. */
@Tag("integration")
class OAuthIntegrationTest {
    private static final List<String> ENDPOINTS = List.of("dataplane.oauth2.jwks.uri",
            "dataplane.oauth2.token.endpoint", "dataplane.oauth2.advertised.jwks.uri");

    static Stream<Arguments> missingOrBlankConfiguration() {
        return oauthValues("https://identity.example.test").keySet().stream()
                .flatMap(key -> Stream.of(null, "", " ", "\t\r\n").map(value -> Arguments.of(key, value)));
    }

    @ParameterizedTest(name = "{0} rejects missing/blank value [{1}]")
    @MethodSource("missingOrBlankConfiguration")
    void failsFastForRequiredConfiguration(String key, String value) {
        var values = new HashMap<>(oauthValues("https://identity.example.test"));
        if (value == null) {
            values.remove(key);
        } else {
            values.put(key, value);
        }
        assertConfigurationFailure(values, key);
    }

    static Stream<Arguments> invalidEndpoints() {
        return ENDPOINTS.stream().flatMap(key -> Stream.of("not a URI", "/relative", "https://",
                "https:///missing-host", "https:token", "file:///keys", "ftp://identity.example.test/token",
                "http://identity.example.test/token", "http://192.0.2.1/token",
                "http://localhost.example.test/token", "https://user:password@identity.example.test/token",
                "http://user:password@localhost/token", "https://identity.example.test/token#fragment",
                "http://localhost/token#fragment").map(uri -> Arguments.of(key, uri)));
    }

    @ParameterizedTest(name = "{0} rejects {1}")
    @MethodSource("invalidEndpoints")
    void failsFastForInvalidEndpoint(String key, String uri) {
        var values = new HashMap<>(oauthValues("https://identity.example.test"));
        values.put(key, uri);
        assertConfigurationFailure(values, key);
    }

    static Stream<Arguments> validEndpoints() {
        return ENDPOINTS.stream().flatMap(key -> Stream.of("https://identity.example.test:8443/oauth",
                "http://localhost:8080/oauth", "http://127.0.0.1:8080/oauth", "http://[::1]:8080/oauth")
                .map(uri -> Arguments.of(key, uri)));
    }

    @ParameterizedTest(name = "{0} accepts {1}")
    @MethodSource("validEndpoints")
    void acceptsHttpsAndExplicitLoopbackHttp(String key, String uri) {
        var values = new HashMap<>(oauthValues("https://identity.example.test"));
        values.put(key, uri);
        assertConfiguration(OAuthConfiguration.from(config(values)), values);
    }

    private static void assertConfigurationFailure(Map<String, String> values, String key) {
        var failure = assertThrows(IllegalArgumentException.class, () -> OAuthConfiguration.from(config(values)));
        assertNotNull(failure.getMessage());
        assertTrue(failure.getMessage().contains(key)
                || failure.getMessage().contains(key.toUpperCase(Locale.ROOT).replace('.', '_')));
    }

    private static void assertConfiguration(OAuthConfiguration configuration, Map<String, String> values) {
        assertEquals(values.get("dataplane.oauth2.jwks.uri"), configuration.jwksUri());
        var profile = configuration.authorizationProfile();
        assertEquals("oauth2_client_credentials", profile.getType());
        assertEquals(values.get("dataplane.oauth2.token.endpoint"), profile.stringAttribute("tokenEndpoint"));
        assertEquals(values.get("dataplane.oauth2.client.id"), profile.stringAttribute("clientId"));
        assertEquals(values.get("dataplane.oauth2.client.secret"), profile.stringAttribute("clientSecret"));
        assertEquals(values.get("dataplane.oauth2.advertised.jwks.uri"), profile.stringAttribute("jwksUri"));
    }

    @Test
    void registrationAdvertisesLocalMetadataNotPeerCredentials() throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var oauth = OAuthConfiguration.from(config(h.localValues));
            assertConfiguration(oauth, h.localValues);
            assertNotEquals(oauth.jwksUri(), oauth.authorizationProfile().stringAttribute("jwksUri"));
            h.plane.registerOn(h.cpBase).orElseThrow();
            var registration = take(h.registrations);
            assertEquals("PUT", registration.method());
            assertNull(registration.authorization(), "SDK registration is currently unauthenticated");
            assertEquals("synthetic-dataplane", registration.body().path("dataplaneId").asText());
            assertEquals("http://localhost/synthetic-dataplane", registration.body().path("endpoint").asText());
            assertEquals(JSON.valueToTree(oauth.authorizationProfile()), registration.body().path("authorization"));
            assertTrue(h.tokenRequests.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
        }
    }

    static Stream<Arguments> rejectedRequests() {
        return Stream.of("prepare", "start").flatMap(operation -> Stream.of("missing", "wrong-scheme-malformed-token",
                "malformed", "unsigned", "invalid-signature", "no-sub", "expired", "unknown-cp")
                .map(kind -> Arguments.of(operation, kind)));
    }

    @ParameterizedTest(name = "{0} rejects {1}")
    @MethodSource("rejectedRequests")
    void sdkRejectsInvalidInboundAuthorizationWithoutPersistingFlow(String operation, String kind) throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var valid = claims("controlplane", "synthetic-dataplane", false);
            var authorization = switch (kind) {
                case "missing" -> null;
                case "wrong-scheme-malformed-token" -> "Basic " + bearer(h.signingKey, valid).substring(7);
                case "malformed" -> "Bearer not-a-jwt";
                case "unsigned" -> "Bearer " + new PlainJWT(valid).serialize();
                case "invalid-signature" -> bearer(new RSAKeyGenerator(2048)
                        .keyID(h.signingKey.getKeyID()).generate(), valid);
                case "no-sub" -> bearer(h.signingKey, claims(null, "synthetic-dataplane", false));
                case "expired" -> bearer(h.signingKey, claims("controlplane", "synthetic-dataplane", true));
                case "unknown-cp" -> bearer(h.signingKey, claims("unknown-controlplane", "synthetic-dataplane", false));
                default -> throw new IllegalArgumentException(kind);
            };
            if (kind.equals("unknown-cp")) {
                assertEquals("unknown-controlplane", h.plane.extractControlplaneId(authorization).orElseThrow());
                assertTrue(h.plane.controlPlaneStore().findById("unknown-controlplane").failed());
                var fields = message("unknown", PULL, null);
                var result = operation.equals("prepare")
                        ? h.plane.prepare("unknown-controlplane", JSON.convertValue(fields, DataFlowPrepareMessage.class))
                        : h.plane.start("unknown-controlplane", JSON.convertValue(fields, DataFlowStartMessage.class));
                assertTrue(result.failed());
                assertInstanceOf(ControlPlaneNotRegistered.class, result.getException());
            } else if (authorization != null) {
                assertTrue(h.plane.extractControlplaneId(authorization).failed());
            }
            var id = operation + "-" + kind;
            var response = h.post(operation, message(id, PULL, null), authorization);
            assertEquals(401, response.statusCode(), response.body());
            assertTrue(h.plane.getById(id).failed());
            h.backend.close();
            assertTrue(h.outcomes.isEmpty());
            assertTrue(h.callbacks.isEmpty());
            assertTrue(h.tokenRequests.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"prepare", "start"})
    void sdkCurrentlyAcceptsNonBearerPrefixWhenJwtRemainsIntact(String operation) throws Exception {
        try (var h = new SinglePlaneFixture()) {
            // SDK 1.2.1 removes seven characters without checking the authorization scheme.
            var header = "Digest " + bearer(h.signingKey,
                    claims("controlplane", "synthetic-dataplane", false)).substring(7);
            assertEquals("controlplane", h.plane.extractControlplaneId(header).orElseThrow());
            var id = operation + "-non-bearer";
            var response = h.post(operation, message(id, PULL, null), header);
            assertEquals(200, response.statusCode(), response.body());
            assertEquals("controlplane", h.plane.getById(id).orElseThrow().getControlplaneId());
            h.backend.close();
            assertTrue(h.outcomes.isEmpty());
            assertTrue(h.callbacks.isEmpty());
            assertTrue(h.tokenRequests.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"prepare", "start"})
    void signedJwksSubjectSelectsRegisteredControlPlane(String operation) throws Exception {
        try (var h = new SinglePlaneFixture()) {
            assertEquals("controlplane", h.plane.extractControlplaneId(
                    bearer(h.signingKey, claims("controlplane", "synthetic-dataplane", false))).orElseThrow());
            var id = "authorized-" + operation;
            var body = h.accept(operation, id, PULL, null);
            assertEquals("controlplane", h.plane.getById(id).orElseThrow().getControlplaneId());
            if (operation.equals("start")) {
                assertEquals(h.source().endpoint(), body.path("dataAddress").path("endpoint").asText());
                assertEquals(200, h.get(id + "/status").statusCode(),
                        "SDK status currently does not require Authorization");
                assertEquals(200, h.post(id + "/completed", Map.of(), null).statusCode(),
                        "SDK completed currently does not require Authorization");
            } else {
                assertTrue(body.path("dataAddress").isMissingNode() || body.path("dataAddress").isNull());
            }
            h.backend.close();
            assertTrue(h.outcomes.isEmpty());
            assertTrue(h.callbacks.isEmpty());
            assertTrue(h.tokenRequests.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
        }
    }

    @Test
    void pushConsumerPreparationAndStartedAcknowledgementSubmitNoBackendJob() throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var body = h.accept("prepare", "push-consumer", PUSH, null);
            assertEquals(h.sink().endpoint(), body.path("dataAddress").path("endpoint").asText());
            assertEquals(h.sink(), h.plane.getById("push-consumer").orElseThrow().getDataAddress());
            assertEquals(200, h.post("push-consumer/started", Map.of("messageId", "ack"), null).statusCode());
            h.accepted.countDown();
            h.backend.close();
            assertTrue(h.outcomes.isEmpty());
            assertTrue(h.callbacks.isEmpty());
            assertTrue(h.tokenRequests.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
        }
    }

    static Stream<Arguments> outboundTransfers() {
        return Stream.of(PUSH, PULL).flatMap(profile -> Stream.of(false, true)
                .map(fail -> Arguments.of(profile, fail)));
    }

    @ParameterizedTest(name = "outbound OAuth {0}, HTTP failure={1}")
    @MethodSource("outboundTransfers")
    void realPeerClientCredentialsAuthenticateTerminalCallbacks(String profile, boolean fail) throws Exception {
        try (var h = new SinglePlaneFixture()) {
            var id = "outbound-transfer";
            var address = fail ? address(h.cpBase + "/failure", profile.equals(PUSH)) : profile.equals(PUSH) ? h.sink() : h.source();
            if (profile.equals(PUSH)) {
                h.accept("start", id, profile, address);
            } else {
                h.accept("prepare", id, profile, null);
                var response = h.post(id + "/started", Map.of("messageId", "started", "dataAddress", address), null);
                assertEquals(200, response.statusCode(), response.body());
            }
            assertEquals("STARTED", h.plane.getById(id).orElseThrow().getState().name());
            assertEquals(address, h.plane.getById(id).orElseThrow().getDataAddress());
            assertTrue(h.callbacks.isEmpty(), "Callbacks gated until SDK acceptance and persistence");
            h.accepted.countDown();
            var outcome = take(h.outcomes);
            assertEquals(id, outcome.id());
            assertNull(outcome.notificationFailure());
            assertEquals(fail, outcome.backendFailure() != null);
            if (fail) {
                assertTrue(outcome.backendFailure().getMessage().contains("503"));
            }
            var callback = take(h.callbacks);
            assertEquals("/transfers/" + id + "/dataflow/" + (fail ? "errored" : "completed"), callback.path());
            assertEquals("POST", callback.method());
            assertEquals(id, callback.body().path("dataFlowId").asText());
            assertEquals(fail ? "TERMINATED" : "COMPLETED", callback.body().path("state").asText());
            assertFalse(callback.body().path("messageId").asText().isBlank());
            assertEquals("Bearer " + h.accessToken, callback.authorization());
            var jwt = SignedJWT.parse(h.accessToken);
            var advertisedKeys = h.fetchAdvertisedJwks();
            var callbackSigningKey = assertInstanceOf(RSAKey.class,
                    advertisedKeys.getKeyByKeyId(jwt.getHeader().getKeyID()));
            assertFalse(callbackSigningKey.isPrivate(), "Advertised JWKS contains public signing material only");
            assertTrue(jwt.verify(new RSASSAVerifier(callbackSigningKey)));
            assertEquals("synthetic-dataplane", jwt.getJWTClaimsSet().getSubject());
            assertEquals(List.of("controlplane"), jwt.getJWTClaimsSet().getAudience());
            var token = take(h.tokenRequests);
            assertEquals("/peer-token", token.path(), "Use registered peer token endpoint, not local metadata");
            assertEquals("POST", token.method());
            assertEquals("application/x-www-form-urlencoded", token.contentType());
            assertEquals(Map.of("grant_type", "client_credentials", "client_id", h.peerClientId,
                    "client_secret", h.peerClientSecret), token.parameters());
            h.backend.close();
            assertTrue(h.outcomes.isEmpty());
            assertTrue(h.callbacks.isEmpty());
            assertTrue(h.tokenRequests.isEmpty());
            assertTrue(h.fixtureFailures.isEmpty());
            assertEquals(address, h.plane.getById(id).orElseThrow().getDataAddress());
            assertEquals(fail ? "TERMINATED" : "COMPLETED", h.plane.getById(id).orElseThrow().getState().name());
        }
    }
}

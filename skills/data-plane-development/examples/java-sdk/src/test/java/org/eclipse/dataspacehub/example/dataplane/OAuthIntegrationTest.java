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

package org.eclipse.dataspacehub.example.dataplane;

import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import org.eclipse.dataplane.domain.registration.AuthorizationProfile;
import org.eclipse.dataplane.domain.registration.ControlPlaneRegistrationMessage;
import org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.JSON;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.PULL;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.PUSH;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.bearer;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.claims;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.message;
import static org.eclipse.dataspacehub.example.dataplane.fixtures.SinglePlaneFixture.take;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OAuth 2.0 client credentials handling of the real SDK: advertised OAuth configuration, inbound token validation,
 * flow ownership and outbound callback authentication. Evidence for supported SDK claims, not full OAuth profile conformance.
 */
@Tag("integration")
class OAuthIntegrationTest {

    @Test
    void registration_oauthConfigured_shouldAdvertiseOwnOAuthConfiguration() throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.plane.registerOn(fixture.cpBase).orElseThrow();

            var registration = take(fixture.registrations);
            assertEquals("PUT", registration.method());
            assertEquals(JSON.valueToTree(fixture.localProfile), registration.body().path("authorization"));
            assertNotEquals(fixture.peerClientId, registration.body().path("authorization").path("clientId").asText());
            fixture.assertNoFurtherActivity();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "unsigned", "invalid-signature", "no-sub", "expired", "unknown-cp",
            "no-iss", "wrong-iss", "no-aud", "wrong-aud"})
    void prepare_invalidAuthorization_shouldReturn401WithoutPersistingFlow(String kind) throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            var valid = claims("controlplane", "synthetic-dataplane", false);
            var authorization = switch (kind) {
                case "missing" -> null;
                case "unsigned" -> "Bearer " + new PlainJWT(valid).serialize();
                case "invalid-signature" -> bearer(new RSAKeyGenerator(2048)
                        .keyID(fixture.signingKey.getKeyID()).generate(), valid);
                case "no-sub" -> bearer(fixture.signingKey, claims(null, "synthetic-dataplane", false));
                case "expired" -> bearer(fixture.signingKey, claims("controlplane", "synthetic-dataplane", true));
                case "unknown-cp" -> bearer(fixture.signingKey,
                        claims("unknown-controlplane", "synthetic-dataplane", false));
                case "no-iss" -> bearer(fixture.signingKey, new JWTClaimsSet.Builder(valid).issuer(null).build());
                case "wrong-iss" -> bearer(fixture.signingKey, new JWTClaimsSet.Builder(valid).issuer("other").build());
                case "no-aud" -> bearer(fixture.signingKey, claims("controlplane", null, false));
                case "wrong-aud" -> bearer(fixture.signingKey, claims("controlplane", "other-dataplane", false));
                default -> throw new IllegalArgumentException(kind);
            };

            var response = fixture.post("prepare", message(kind, PULL, null), authorization);

            assertEquals(401, response.statusCode(), response.body());
            assertTrue(fixture.plane.getById(kind).failed());
            fixture.assertNoFurtherActivity();
        }
    }

    @Test
    void prepare_validToken_shouldSelectRegisteredControlPlane() throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.accept("prepare", "authorized", PULL, null);

            assertEquals("controlplane", fixture.plane.getById("authorized").orElseThrow().getControlplaneId());
            fixture.assertNoFurtherActivity();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"status", "started", "completed", "suspend", "resume", "terminate"})
    void flowOperation_otherControlPlane_shouldReturn403AndKeepFlow(String operation) throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.accept("prepare", "owned", PULL, null);
            fixture.plane.registerControlPlane(new ControlPlaneRegistrationMessage("other-controlplane",
                    URI.create(fixture.cpBase), new AuthorizationProfile("oauth2_client_credentials"))).orElseThrow();
            var otherToken = bearer(fixture.signingKey, claims("other-controlplane", "synthetic-dataplane", false));

            var response = flowOperation(fixture, operation, otherToken);

            assertEquals(403, response.statusCode(), response.body());
            assertEquals("PREPARED", fixture.plane.getById("owned").orElseThrow().getState().name());
            fixture.assertNoFurtherActivity();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"status", "started", "completed", "suspend", "resume", "terminate"})
    void flowOperation_missingAuthorization_shouldReturn401AndKeepFlow(String operation) throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.accept("prepare", "owned", PULL, null);

            var response = flowOperation(fixture, operation, null);

            assertEquals(401, response.statusCode(), response.body());
            assertEquals("PREPARED", fixture.plane.getById("owned").orElseThrow().getState().name());
            fixture.assertNoFurtherActivity();
        }
    }

    @Test
    void callback_transferFinished_shouldAuthenticateWithPeerClientCredentials() throws Exception {
        try (var fixture = new SinglePlaneFixture()) {
            fixture.accept("start", "outbound", PUSH, fixture.sink());
            fixture.accepted.countDown();
            take(fixture.outcomes);

            var token = take(fixture.tokenRequests);
            assertEquals("/peer-token", token.path(), "Use the registered peer token endpoint, not the own one");
            assertEquals("application/x-www-form-urlencoded", token.contentType());
            assertEquals(Map.of("grant_type", "client_credentials", "client_id", fixture.peerClientId,
                    "client_secret", fixture.peerClientSecret), token.parameters());
            assertEquals("Bearer " + fixture.accessToken, take(fixture.callbacks).authorization());
            fixture.assertNoFurtherActivity();
        }
    }

    private static HttpResponse<String> flowOperation(SinglePlaneFixture fixture, String operation,
                                                      String authorization) throws Exception {
        if (operation.equals("status")) {
            return fixture.get("owned/status", authorization);
        }
        return fixture.post("owned/" + operation, Map.of("messageId", operation), authorization);
    }
}

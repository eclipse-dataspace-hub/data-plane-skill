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

package org.eclipse.dataspacehub.example.dataplane.fixtures;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.eclipse.dataplane.Dataplane;
import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.registration.AuthorizationProfile;
import org.eclipse.dataplane.domain.registration.ControlPlaneRegistrationMessage;
import org.eclipse.dataplane.domain.registration.Oauth2ClientCredentialsAuthorization;
import org.eclipse.dataplane.port.DataPlaneSignalingApiController;
import org.eclipse.dataspacehub.example.dataplane.api.TransferController;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.eclipse.dataspacehub.example.dataplane.config.ConfigProvider;
import org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration;
import org.eclipse.dataspacehub.example.dataplane.logic.FlowStateLookup;
import org.eclipse.dataspacehub.example.dataplane.logic.OnCompletedAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnPrepareAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnStartAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnStartedAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OnTerminateAction;
import org.eclipse.dataspacehub.example.dataplane.logic.OutcomeReporter;
import org.eclipse.dataspacehub.example.dataplane.server.JettyManager;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_ADVERTISED_JWKS_URI_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_CLIENT_ID_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_CLIENT_SECRET_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_ISSUER_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_JWKS_URI_KEY;
import static org.eclipse.dataspacehub.example.dataplane.config.OAuthConfiguration.OAUTH2_TOKEN_ENDPOINT_KEY;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * One data plane with the real SDK, the example's actions and the stand-in backend, served over HTTP, plus a
 * development-only control plane that also acts as OAuth token and key server.
 *
 * <p>The control plane records what it receives in queues ({@link #registrations}, {@link #tokenRequests},
 * {@link #callbacks}); backend results and their notification to the control plane are recorded in
 * {@link #outcomes}. Backend results are only reported after {@link #accepted} has been released, because SDK actions
 * enqueue work before the SDK saves the accepted request.
 */
public final class SinglePlaneFixture implements AutoCloseable {
    public static final ObjectMapper JSON = new ObjectMapper();
    public static final String PUSH = "https://w3id.org/dspace-sig/profile/http-push";
    public static final String PULL = "https://w3id.org/dspace-sig/profile/http-pull";
    /** Issuer of the synthetic control plane's tokens, configured as the expected {@code iss}. */
    public static final String ISSUER = "synthetic-controlplane";
    public final RSAKey signingKey;
    public final String accessToken = "synthetic-access-token-" + UUID.randomUUID();
    public final String peerClientId = "peer+" + UUID.randomUUID();
    public final String peerClientSecret = UUID.randomUUID() + " &=+";
    public final BlockingQueue<Registration> registrations = new LinkedBlockingQueue<>();
    public final BlockingQueue<TokenRequest> tokenRequests = new LinkedBlockingQueue<>();
    public final BlockingQueue<Callback> callbacks = new LinkedBlockingQueue<>();
    public final BlockingQueue<Outcome> outcomes = new LinkedBlockingQueue<>();
    public final BlockingQueue<Throwable> fixtureFailures = new LinkedBlockingQueue<>();
    public final CountDownLatch accepted = new CountDownLatch(1);
    public final AuthorizationProfile localProfile;
    public final String cpBase;
    private final String base;
    public final Dataplane plane;
    private final OutcomeReporter reporter;
    public BackendService backend;
    private final JettyManager server = new JettyManager();
    private final HttpClient client = HttpClient.newHttpClient();
    private final ExecutorService httpWorkers = Executors.newCachedThreadPool();
    private final HttpServer cp;

    /** A data plane registration received by the control plane. */
    public record Registration(String method, String authorization, JsonNode body) {}
    /** A token request received by the control plane's token endpoints. */
    public record TokenRequest(String path, String method, String contentType, Map<String, String> parameters) {}
    /** A data flow callback, such as {@code completed} or {@code errored}, received by the control plane. */
    public record Callback(String path, String method, String authorization, JsonNode body) {}
    /** A backend result and the failure of reporting it to the control plane, if any. */
    public record Outcome(String id, Throwable backendFailure, Throwable notificationFailure) {}

    /**
     * Starts the control plane and the data plane, and registers the control plane at the data plane with its token
     * endpoint and the peer client credentials.
     */
    public SinglePlaneFixture() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        cp = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        cpBase = "http://localhost:" + cp.getAddress().getPort();
        var localValues = oauthValues(cpBase);
        cp.setExecutor(httpWorkers);
        cp.createContext("/", this::handle);
        cp.start();
        try {
            var oauth = OAuthConfiguration.from(config(localValues));
            localProfile = oauth.authorizationProfile();
            // The backend is created after the server starts, so the actions are created when they are called.
            var states = FlowStateLookup.of(this::plane);
            plane = Dataplane.newInstance().id("synthetic-dataplane")
                    .endpoint(URI.create("http://localhost/synthetic-dataplane"))
                    .authorizationProfile(oauth.authorizationProfile())
                    .registerAuthorization(new Oauth2ClientCredentialsAuthorization(oauth.jwksUri(), oauth.issuer(),
                            "synthetic-dataplane"))
                    .onPrepare(flow -> new OnPrepareAction(backend, states).action(flow))
                    .onStart(flow -> new OnStartAction(backend, states).action(flow))
                    .onStarted(flow -> new OnStartedAction(backend).action(flow))
                    .onCompleted(new OnCompletedAction())
                    .onTerminate(flow -> new OnTerminateAction(backend, states).action(flow)).build();
            reporter = new OutcomeReporter(plane);
            plane.registerControlPlane(new ControlPlaneRegistrationMessage("controlplane", URI.create(cpBase),
                    new AuthorizationProfile("oauth2_client_credentials")
                            .withAttribute("tokenEndpoint", cpBase + "/peer-token")
                            .withAttribute("clientId", peerClientId).withAttribute("clientSecret", peerClientSecret)
                            .withAttribute("jwksUri", cpBase + "/jwks"))).orElseThrow();
            server.configureServer(0, "/nested/api");
            server.registerController(new DataPlaneSignalingApiController(plane));
            server.registerController(new TransferController());
            server.startServer().orElseThrow();
            base = "http://localhost:" + server.getLocalPort() + "/nested/api";
            backend = new BackendService(base + "///", 0);
            backend.onCompleted(id -> notifyOutcome(id, null));
            backend.onErrored(this::notifyOutcome);
        } catch (Exception | Error failure) {
            close();
            throw failure;
        }
    }

    private Dataplane plane() {
        return plane;
    }

    private void notifyOutcome(String id, Throwable failure) {
        try {
            // SDK actions enqueue work before saving the accepted request; do not race that save.
            assertTrue(accepted.await(10, TimeUnit.SECONDS), "SDK acceptance gate timed out");
            var result = failure == null ? reporter.completed(id) : reporter.errored(id, failure);
            outcomes.add(new Outcome(id, failure, result.failed() ? result.getException() : null));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            fixtureFailures.add(error);
        } catch (Throwable error) {
            fixtureFailures.add(error);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                var path = exchange.getRequestURI().getPath();
                switch (path) {
                    case "/jwks" -> respond(exchange,
                            new JWKSet(signingKey.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8));
                    case "/peer-token", "/local-token" -> {
                        var form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                        var parameters = new HashMap<String, String>();
                        for (var pair : form.split("&")) {
                            var parts = pair.split("=", 2);
                            assertNull(parameters.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                                    URLDecoder.decode(parts[1], StandardCharsets.UTF_8)), "Duplicate token field");
                        }
                        tokenRequests.add(new TokenRequest(path, exchange.getRequestMethod(),
                                exchange.getRequestHeaders().getFirst("Content-Type"), Map.copyOf(parameters)));
                        respond(exchange, JSON.writeValueAsBytes(Map.of("access_token", accessToken,
                                "token_type", "Bearer", "expires_in", 600)));
                    }
                    case "/dataplanes" -> {
                        registrations.add(new Registration(exchange.getRequestMethod(),
                                exchange.getRequestHeaders().getFirst("Authorization"),
                                JSON.readTree(exchange.getRequestBody())));
                        exchange.sendResponseHeaders(200, -1);
                    }
                    case "/failure" -> {
                        exchange.getRequestBody().transferTo(java.io.OutputStream.nullOutputStream());
                        exchange.sendResponseHeaders(503, -1);
                    }
                    default -> {
                        assertTrue(path.startsWith("/transfers/"), "Unexpected fixture route: " + path);
                        callbacks.add(new Callback(path, exchange.getRequestMethod(),
                                exchange.getRequestHeaders().getFirst("Authorization"),
                                JSON.readTree(exchange.getRequestBody())));
                        exchange.sendResponseHeaders(200, -1);
                    }
                }
            } catch (Exception | AssertionError failure) {
                fixtureFailures.add(failure);
                exchange.sendResponseHeaders(500, -1);
            }
        }
    }

    private static void respond(HttpExchange exchange, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
    }

    /**
     * Sends a POST request to the data plane's signaling API.
     *
     * @param path path below {@code /v1/dataflows/}, for example {@code prepare} or {@code <id>/started}
     * @param body request body, serialized as JSON
     * @param authorization value of the {@code Authorization} header, or {@code null} to send none
     */
    public HttpResponse<String> post(String path, Object body, String authorization) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + "/v1/dataflows/" + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a GET request to the data plane's signaling API.
     *
     * @param path path below {@code /v1/dataflows/}, for example {@code <id>/status}
     * @param authorization value of the {@code Authorization} header, or {@code null} to send none
     */
    public HttpResponse<String> get(String path, String authorization) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + "/v1/dataflows/" + path))
                .timeout(Duration.ofSeconds(10)).GET();
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a prepare or start message authorized by the control plane and asserts that the data plane accepted it.
     *
     * @param operation {@code prepare} or {@code start}
     * @param address the message's DataAddress, or {@code null} to send none
     * @return the response body
     */
    public JsonNode accept(String operation, String id, String profile, DataAddress address) throws Exception {
        var response = post(operation, message(id, profile, address), controlPlaneToken());
        assertEquals(200, response.statusCode(), response.body());
        var body = JSON.readTree(response.body());
        assertEquals(operation.equals("prepare") ? "PREPARED" : "STARTED", body.path("state").asText());
        assertEquals(id, body.path("dataFlowId").asText());
        assertFalse(body.path("messageId").asText().isBlank());
        body.fieldNames().forEachRemaining(field -> assertFalse(body.get(field).isNull(), field + " must be omitted, not null"));
        assertFalse(body.path("dataAddress").has("endpointProperties"), "Empty endpointProperties must be omitted");
        return body;
    }

    /** Releases the acceptance gate, drains the backend and asserts that nothing else was observed. */
    public void assertNoFurtherActivity() {
        accepted.countDown();
        backend.close();
        assertTrue(outcomes.isEmpty(), "Unexpected backend outcomes: " + outcomes);
        assertTrue(callbacks.isEmpty(), "Unexpected callbacks: " + callbacks);
        assertTrue(tokenRequests.isEmpty(), "Unexpected token requests: " + tokenRequests);
        assertTrue(fixtureFailures.isEmpty(), "Fixture failures: " + fixtureFailures);
    }

    /** Returns a valid {@code Authorization} header value for requests from the registered control plane. */
    public String controlPlaneToken() throws Exception {
        return bearer(signingKey, claims("controlplane", "synthetic-dataplane", false));
    }

    /** Returns the address of the data plane's own stand-in pull source. */
    public DataAddress source() {
        return address(backend.pullEndpoint().toString(), false);
    }

    /** Returns the address of the data plane's own stand-in push sink. */
    public DataAddress sink() {
        return address(backend.pushEndpoint().toString(), true);
    }

    /** Creates an HTTP push or pull DataAddress for the given endpoint. */
    public static DataAddress address(String endpoint, boolean push) {
        return new DataAddress(push ? HTTP_PUSH_ENDPOINT_TYPE : HTTP_PULL_ENDPOINT_TYPE, endpoint, null);
    }

    /**
     * Creates a prepare or start message with synthetic values.
     *
     * @param address the DataAddress, or {@code null} to omit it
     */
    public static Map<String, Object> message(String id, String profile, DataAddress address) {
        var fields = new HashMap<>(Map.of("messageId", id, "dataFlowId", id, "profile", profile,
                "participantId", "participant", "counterPartyId", "counterparty", "dataspaceContext", "demo",
                "agreementId", "agreement", "datasetId", "synthetic", "claims", Map.of()));
        if (address != null) {
            fields.put("dataAddress", address);
        }
        return fields;
    }

    private static Map<String, String> oauthValues(String base) {
        return Map.of(OAUTH2_JWKS_URI_KEY, base + "/jwks",
                OAUTH2_TOKEN_ENDPOINT_KEY, base + "/local-token",
                OAUTH2_CLIENT_ID_KEY, "local+" + UUID.randomUUID(),
                OAUTH2_CLIENT_SECRET_KEY, UUID.randomUUID() + " &=+",
                OAUTH2_ADVERTISED_JWKS_URI_KEY, base + "/local-jwks",
                OAUTH2_ISSUER_KEY, ISSUER);
    }

    private static ConfigProvider config(Map<String, String> values) {
        return new ConfigProvider() {
            @Override
            public String get(String key) { return values.get(key); }
        };
    }

    /**
     * Creates token claims issued by the synthetic control plane.
     *
     * @param subject the {@code sub} claim, or {@code null} to omit it
     * @param expired whether the token expired beyond the default clock skew
     */
    public static JWTClaimsSet claims(String subject, String audience, boolean expired) {
        var now = Instant.now();
        return new JWTClaimsSet.Builder().issuer(ISSUER).subject(subject).audience(audience)
                .issueTime(Date.from(now.minusSeconds(expired ? 1200 : 5)))
                .expirationTime(Date.from(now.plusSeconds(expired ? -600 : 600)))
                .jwtID(UUID.randomUUID().toString()).build();
    }

    /** Signs the claims with the given key and returns them as a {@code Bearer} header value. */
    public static String bearer(RSAKey key, JWTClaimsSet claims) throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return "Bearer " + jwt.serialize();
    }

    /** Waits up to 10 seconds for the next element of the queue and fails if none arrives. */
    public static <T> T take(BlockingQueue<T> queue) throws InterruptedException {
        var result = queue.poll(10, TimeUnit.SECONDS);
        assertNotNull(result, "Timed out waiting for HTTP/backend observation");
        return result;
    }

    /** Releases the acceptance gate and stops the backend, the data plane and the control plane. */
    @Override
    public void close() throws Exception {
        accepted.countDown();
        try {
            if (backend != null) {
                backend.close();
            }
        } finally {
            try {
                cp.stop(0);
                httpWorkers.shutdownNow();
                assertTrue(httpWorkers.awaitTermination(10, TimeUnit.SECONDS));
            } finally {
                try {
                    server.stopServer().orElseThrow();
                } finally {
                    client.close();
                }
            }
        }
    }
}

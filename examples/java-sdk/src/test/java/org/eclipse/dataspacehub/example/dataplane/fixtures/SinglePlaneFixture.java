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
import org.eclipse.dataspacehub.example.dataplane.logic.*;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;

/** Real SDK and HTTP backend with a development-only CP/token server. */
public final class SinglePlaneFixture implements AutoCloseable {
    public static final ObjectMapper JSON = new ObjectMapper();
    public static final String PUSH = "https://w3id.org/dspace-sig/profile/http-push";
    public static final String PULL = "https://w3id.org/dspace-sig/profile/http-pull";
    public final RSAKey signingKey;
    public final RSAKey callbackKey;
    public final String accessToken;
    public final String peerClientId = "peer+" + UUID.randomUUID();
    public final String peerClientSecret = UUID.randomUUID() + " &=+";
    public final BlockingQueue<Registration> registrations = new LinkedBlockingQueue<>();
    public final BlockingQueue<TokenRequest> tokenRequests = new LinkedBlockingQueue<>();
    public final BlockingQueue<Callback> callbacks = new LinkedBlockingQueue<>();
    public final BlockingQueue<Outcome> outcomes = new LinkedBlockingQueue<>();
    public final BlockingQueue<Throwable> fixtureFailures = new LinkedBlockingQueue<>();
    public final CountDownLatch accepted = new CountDownLatch(1);
    public final Map<String, String> localValues;
    public final String cpBase;
    public final String base;
    public final Dataplane plane;
    public BackendService backend;
    private final JettyManager server = new JettyManager();
    private final HttpClient client = HttpClient.newHttpClient();
    private final ExecutorService httpWorkers = Executors.newCachedThreadPool();
    private final HttpServer cp;

    public record Registration(String method, String authorization, JsonNode body) {}
    public record TokenRequest(String path, String method, String contentType, Map<String, String> parameters) {}
    public record Callback(String path, String method, String authorization, JsonNode body) {}
    public record Outcome(String id, Throwable backendFailure, Throwable notificationFailure) {}

    public SinglePlaneFixture() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        callbackKey = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        accessToken = bearer(callbackKey, claims("synthetic-dataplane", "controlplane", false)).substring(7);
        cp = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        cpBase = "http://localhost:" + cp.getAddress().getPort();
        localValues = oauthValues(cpBase);
        cp.setExecutor(httpWorkers);
        cp.createContext("/", this::handle);
        cp.start();
        try {
            var oauth = OAuthConfiguration.from(config(localValues));
            plane = Dataplane.newInstance().id("synthetic-dataplane")
                    .endpoint(URI.create("http://localhost/synthetic-dataplane"))
                    .authorizationProfile(oauth.authorizationProfile())
                    .registerAuthorization(new Oauth2ClientCredentialsAuthorization(oauth.jwksUri()))
                    .onPrepare(flow -> new OnPrepareAction(backend).action(flow))
                    .onStart(flow -> new OnStartAction(backend).action(flow))
                    .onStarted(flow -> new OnStartedAction(backend).action(flow))
                    .onCompleted(new OnCompletedAction()).onTerminate(new OnTerminateAction()).build();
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

    private void notifyOutcome(String id, Throwable failure) {
        try {
            // SDK actions enqueue work before saving the accepted request; do not race that save.
            assertTrue(accepted.await(10, TimeUnit.SECONDS), "SDK acceptance gate timed out");
            var result = failure == null ? plane.notifyCompleted(id) : plane.notifyErrored(id, failure);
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
                    case "/jwks", "/local-jwks" -> respond(exchange, new JWKSet(
                            (path.equals("/jwks") ? signingKey : callbackKey).toPublicJWK()).toString()
                            .getBytes(StandardCharsets.UTF_8));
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

    public HttpResponse<String> post(String operation, Object body, String authorization) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + "/v1/dataflows/" + operation))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    public HttpResponse<String> get(String operation) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(base + "/v1/dataflows/" + operation))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    public JWKSet fetchAdvertisedJwks() throws Exception {
        var endpoint = localValues.get("dataplane.oauth2.advertised.jwks.uri");
        var response = client.send(HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        return JWKSet.parse(response.body());
    }

    public JsonNode accept(String operation, String id, String profile, DataAddress address) throws Exception {
        var response = post(operation, message(id, profile, address),
                bearer(signingKey, claims("controlplane", "synthetic-dataplane", false)));
        assertEquals(200, response.statusCode(), response.body());
        var body = JSON.readTree(response.body());
        assertEquals(operation.equals("prepare") ? "PREPARED" : "STARTED", body.path("state").asText());
        assertEquals(id, body.path("dataFlowId").asText());
        assertFalse(body.path("messageId").asText().isBlank());
        return body;
    }

    public DataAddress source() { return address(backend.pullEndpoint().toString(), false); }
    public DataAddress sink() { return address(backend.pushEndpoint().toString(), true); }

    public static DataAddress address(String endpoint, boolean push) {
        return new DataAddress(push ? HTTP_PUSH_ENDPOINT_TYPE : HTTP_PULL_ENDPOINT_TYPE, endpoint, List.of());
    }

    public static Map<String, Object> message(String id, String profile, DataAddress address) {
        var fields = new HashMap<String, Object>(Map.of("messageId", id, "dataFlowId", id, "profile", profile,
                "participantId", "participant", "counterPartyId", "counterparty", "dataspaceContext", "demo",
                "agreementId", "agreement", "datasetId", "synthetic", "claims", Map.of()));
        if (address != null) {
            fields.put("dataAddress", address);
        }
        return fields;
    }

    public static Map<String, String> oauthValues(String base) {
        return Map.of("dataplane.oauth2.jwks.uri", base + "/jwks",
                "dataplane.oauth2.token.endpoint", base + "/local-token",
                "dataplane.oauth2.client.id", "local+" + UUID.randomUUID(),
                "dataplane.oauth2.client.secret", UUID.randomUUID() + " &=+",
                "dataplane.oauth2.advertised.jwks.uri", base + "/local-jwks");
    }

    public static ConfigProvider config(Map<String, String> values) {
        return new ConfigProvider() {
            @Override
            public String get(String key) { return values.get(key); }
        };
    }

    public static JWTClaimsSet claims(String subject, String audience, boolean expired) {
        var now = Instant.now();
        return new JWTClaimsSet.Builder().issuer("synthetic-controlplane").subject(subject).audience(audience)
                .issueTime(Date.from(now.minusSeconds(expired ? 1200 : 5)))
                .expirationTime(Date.from(now.plusSeconds(expired ? -600 : 600)))
                .jwtID(UUID.randomUUID().toString()).build();
    }

    public static String bearer(RSAKey key, JWTClaimsSet claims) throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return "Bearer " + jwt.serialize();
    }

    public static <T> T take(BlockingQueue<T> queue) throws InterruptedException {
        var result = queue.poll(10, TimeUnit.SECONDS);
        assertNotNull(result, "Timed out waiting for HTTP/backend observation");
        return result;
    }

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

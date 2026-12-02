package org.eclipse.dataspacehub.example.dataplane.fixtures;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.eclipse.dataplane.Dataplane;
import org.eclipse.dataplane.domain.DataAddress;
import org.eclipse.dataplane.domain.registration.ControlPlaneRegistrationMessage;
import org.eclipse.dataplane.domain.registration.Oauth2ClientCredentialsAuthorization;
import org.eclipse.dataplane.port.DataPlaneSignalingApiController;
import org.eclipse.dataspacehub.example.dataplane.api.TransferController;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PULL_ENDPOINT_TYPE;
import static org.eclipse.dataspacehub.example.dataplane.logic.EndpointTypes.HTTP_PUSH_ENDPOINT_TYPE;
import static org.junit.jupiter.api.Assertions.*;

/** Serialized development CP relay and two real data planes; never a production CP. */
public final class TwoPeerTransferFixture implements AutoCloseable {
    public static final String PUSH = "https://w3id.org/dspace-sig/profile/http-push";
    public static final String PULL = "https://w3id.org/dspace-sig/profile/http-pull";
    private static final ObjectMapper JSON = new ObjectMapper();
    public final CountDownLatch accepted = new CountDownLatch(1);
    public final BlockingQueue<Callback> callbacks = new LinkedBlockingQueue<>();
    public final BlockingQueue<TokenRequest> tokenRequests = new LinkedBlockingQueue<>();
    public final BlockingQueue<Throwable> fixtureFailures = new LinkedBlockingQueue<>();
    private final ExecutorService serial = Executors.newSingleThreadExecutor();
    private final ExecutorService httpWorkers = Executors.newCachedThreadPool();
    private final HttpClient client = HttpClient.newHttpClient();
    private final OAuthTestAuthority authority = new OAuthTestAuthority();
    private final HttpServer cp = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    private final String cpBase = "http://localhost:" + cp.getAddress().getPort();
    public final Peer provider;
    public final Peer consumer;
    private Peer active;
    private Peer passive;
    private String flowId;

    public record Callback(String controlplaneId, String operation, JsonNode body, int relayStatus) {}
    public record TokenRequest(String controlplaneId, Map<String, String> parameters) {}
    public record Outcome(String id, Throwable backendFailure, Throwable notificationFailure) {}

    public TwoPeerTransferFixture() throws Exception {
        cp.setExecutor(httpWorkers);
        cp.createContext("/", this::handle);
        cp.start();
        Peer first = null;
        try {
            first = new Peer("provider");
            provider = first;
            consumer = new Peer("consumer");
        } catch (Exception | Error failure) {
            if (first != null) {
                first.close();
            }
            cp.stop(0);
            serial.shutdownNow();
            httpWorkers.shutdownNow();
            client.close();
            throw failure;
        }
    }

    public void correlate(String id, boolean push) {
        flowId = id;
        active = push ? provider : consumer;
        passive = push ? consumer : provider;
    }

    public JsonNode prepare(String id, String profile) throws Exception {
        return status(consumer, "prepare", message(id, profile, null), "PREPARED", id);
    }

    public JsonNode start(String id, String profile, DataAddress address) throws Exception {
        return status(provider, "start", message(id, profile, address), "STARTED", id);
    }

    private JsonNode status(Peer peer, String operation, Object message, String state, String id) throws Exception {
        return serialized(() -> {
            var response = post(peer, operation, message);
            assertEquals(200, response.statusCode(), response.body());
            var body = JSON.readTree(response.body());
            assertEquals(state, body.path("state").asText());
            assertEquals(id, body.path("dataFlowId").asText());
            assertFalse(body.path("messageId").asText().isBlank());
            assertEquals(state, peer.plane.getById(id).orElseThrow().getState().name());
            assertEquals(peer.cpId, peer.plane.getById(id).orElseThrow().getControlplaneId());
            return body;
        });
    }

    public void started(String id, DataAddress address) throws Exception {
        serialized(() -> {
            var response = post(consumer, id + "/started",
                    Map.of("messageId", "started-" + id, "dataAddress", address));
            assertEquals(200, response.statusCode(), response.body());
            assertEquals("STARTED", consumer.plane.getById(id).orElseThrow().getState().name());
            assertEquals(address, consumer.plane.getById(id).orElseThrow().getDataAddress());
            return null;
        });
    }

    public void releaseAfterAcceptance() throws Exception {
        assertEquals("STARTED", provider.plane.getById(flowId).orElseThrow().getState().name());
        assertEquals("STARTED", consumer.plane.getById(flowId).orElseThrow().getState().name());
        assertTrue(callbacks.isEmpty(), "No completion may precede the initial SDK save responses");
        accepted.countDown();
    }

    public DataAddress address(JsonNode body) throws Exception {
        return JSON.treeToValue(body.path("dataAddress"), DataAddress.class);
    }

    public DataAddress failureAddress(boolean push) {
        return new DataAddress(push ? HTTP_PUSH_ENDPOINT_TYPE : HTTP_PULL_ENDPOINT_TYPE, cpBase + "/failure", List.of());
    }

    public Peer active() {
        return active;
    }

    public Peer passive() {
        return passive;
    }

    public void assertHealthy() {
        assertTrue(fixtureFailures.isEmpty(), () -> "Fixture failed: " + fixtureFailures);
    }

    private <T> T serialized(Callable<T> task) throws Exception {
        return serial.submit(task).get(15, TimeUnit.SECONDS);
    }

    private HttpResponse<String> post(Peer peer, String operation, Object message) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(peer.base + "/v1/dataflows/" + operation))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .header("Authorization", authority.bearer(peer.cpId, peer.id))
                .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(message))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static Map<String, Object> message(String id, String profile, DataAddress address) {
        var fields = new HashMap<String, Object>(Map.of("messageId", "initial-" + id, "dataFlowId", id,
                "profile", profile, "participantId", "provider-participant",
                "counterPartyId", "consumer-participant", "dataspaceContext", "test",
                "agreementId", "synthetic-agreement", "datasetId", "synthetic", "claims", Map.of()));
        if (address != null) {
            fields.put("dataAddress", address);
        }
        return fields;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                var path = exchange.getRequestURI().getPath();
                if (path.endsWith("/jwks")) {
                    respond(exchange, 200, authority.jwks().getBytes(StandardCharsets.UTF_8));
                } else if (path.endsWith("/token")) {
                    var peer = path.startsWith("/provider-cp/") ? provider : consumer;
                    assertEquals("/" + peer.cpId + "/token", path);
                    assertEquals("POST", exchange.getRequestMethod());
                    assertEquals("application/x-www-form-urlencoded",
                            exchange.getRequestHeaders().getFirst("Content-Type"));
                    var parameters = new HashMap<String, String>();
                    var form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    for (var field : form.split("&")) {
                        var parts = field.split("=", 2);
                        assertNull(parameters.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                                URLDecoder.decode(parts[1], StandardCharsets.UTF_8)));
                    }
                    assertEquals(Map.of("grant_type", "client_credentials",
                            "client_id", peer.clientId, "client_secret", peer.secret), parameters);
                    tokenRequests.add(new TokenRequest(peer.cpId, Map.copyOf(parameters)));
                    respond(exchange, 200, JSON.writeValueAsBytes(Map.of("access_token",
                            authority.bearer(peer.id, peer.cpId).substring(7),
                            "token_type", "Bearer", "expires_in", 600)));
                } else if (path.equals("/failure")) {
                    exchange.getRequestBody().transferTo(java.io.OutputStream.nullOutputStream());
                    exchange.sendResponseHeaders(503, -1);
                } else {
                    TransferHttpObservation.await(accepted);
                    var body = JSON.readTree(exchange.getRequestBody());
                    var header = exchange.getRequestHeaders().getFirst("Authorization");
                    serialized(() -> {
                        assertEquals("POST", exchange.getRequestMethod());
                        authority.verify(header, active.id, active.cpId);
                        assertEquals(flowId, body.path("dataFlowId").asText());
                        assertFalse(body.path("messageId").asText().isBlank());
                        var operation = path.substring(path.lastIndexOf('/') + 1);
                        assertEquals("/" + active.cpId + "/transfers/" + flowId + "/dataflow/" + operation, path);
                        assertTrue(operation.equals("completed") || operation.equals("errored"));
                        assertEquals(operation.equals("completed") ? "COMPLETED" : "TERMINATED",
                                body.path("state").asText());
                        var relay = post(passive, flowId + (operation.equals("completed") ? "/completed" : "/terminate"),
                                operation.equals("completed") ? Map.of()
                                        : Map.of("messageId", "relay-" + flowId, "reason", body.path("error").asText()));
                        assertEquals(200, relay.statusCode(), relay.body());
                        callbacks.add(new Callback(active.cpId, operation, body, relay.statusCode()));
                        return null;
                    });
                    exchange.sendResponseHeaders(200, -1);
                }
            } catch (Exception | AssertionError failure) {
                fixtureFailures.add(failure);
                respond(exchange, 500, "Test fixture failure".getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private static void respond(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    public final class Peer implements AutoCloseable {
        public final String id;
        public final String cpId;
        private final String clientId;
        private final String secret;
        public final Dataplane plane;
        public final String base;
        public final TransferHttpObservation observation = new TransferHttpObservation(accepted);
        public final BlockingQueue<Outcome> outcomes = new LinkedBlockingQueue<>();
        public final BlockingQueue<byte[]> downloaded = new LinkedBlockingQueue<>();
        private final JettyManager server = new JettyManager();
        public BackendService backend;

        private Peer(String role) throws Exception {
            id = role + "-dataplane";
            cpId = role + "-cp";
            clientId = id + "+client";
            secret = role + "-synthetic &=+";
            server.configureServer(0, "/nested/api");
            var builder = Dataplane.newInstance().id(id).endpoint(URI.create("http://localhost"))
                    .authorizationProfile(authority.profile(cpBase + "/" + cpId, clientId, secret))
                    .registerAuthorization(new Oauth2ClientCredentialsAuthorization(cpBase + "/" + cpId + "/jwks"))
                    .profile(PUSH).profile(PULL)
                    .onPrepare(flow -> new OnPrepareAction(backend).action(flow))
                    .onStart(flow -> new OnStartAction(backend).action(flow))
                    .onStarted(flow -> new OnStartedAction(backend).action(flow))
                    .onCompleted(new OnCompletedAction()).onTerminate(new OnTerminateAction());
            plane = builder.build();
            try {
                server.registerController(new DataPlaneSignalingApiController(plane));
                server.registerController(new TransferController());
                server.registerAdditionalResource(observation);
                server.startServer().orElseThrow();
                base = "http://localhost:" + server.getLocalPort() + "/nested/api";
                builder.endpoint(URI.create(base + "/v1/dataflows")).build();
                backend = new BackendService(base, 100, info -> {
                    if (info.statusCode() < 200 || info.statusCode() >= 300) {
                        return HttpResponse.BodySubscribers.discarding();
                    }
                    return HttpResponse.BodySubscribers.mapping(HttpResponse.BodySubscribers.ofByteArray(), bytes -> {
                        downloaded.add(bytes);
                        return null;
                    });
                });
                plane.registerControlPlane(new ControlPlaneRegistrationMessage(cpId,
                        URI.create(cpBase + "/" + cpId),
                        authority.profile(cpBase + "/" + cpId, clientId, secret))).orElseThrow();
                backend.onCompleted(flow -> notifyTerminal(flow, null));
                backend.onErrored(this::notifyTerminal);
            } catch (Exception | Error failure) {
                close();
                throw failure;
            }
        }

        private void notifyTerminal(String id, Throwable failure) {
            try {
                TransferHttpObservation.await(accepted);
                var result = failure == null ? plane.notifyCompleted(id) : plane.notifyErrored(id, failure);
                outcomes.add(new Outcome(id, failure, result.failed() ? result.getException() : null));
            } catch (Exception notificationFailure) {
                outcomes.add(new Outcome(id, failure, notificationFailure));
            }
        }

        @Override
        public void close() throws Exception {
            try {
                if (backend != null) {
                    backend.close();
                }
            } finally {
                server.stopServer().orElseThrow();
            }
        }
    }

    @Override
    public void close() throws Exception {
        accepted.countDown();
        try {
            provider.close();
        } finally {
            try {
                consumer.close();
            } finally {
                cp.stop(0);
                serial.shutdownNow();
                httpWorkers.shutdownNow();
                client.close();
            }
        }
    }
}

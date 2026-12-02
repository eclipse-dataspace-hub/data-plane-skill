package org.eclipse.dataspacehub.example.dataplane;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.eclipse.dataspacehub.example.dataplane.api.TransferController;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService.Direction;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService.Job;
import org.eclipse.dataspacehub.example.dataplane.server.JettyManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(45)
@Tag("integration")
class BackendIntegrationTest {
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final ObjectMapper JSON = new ObjectMapper();
    // Normative content from docs/stand-in-backend.md, independent of BackendService.PAYLOAD formatting.
    private static final JsonNode STAND_IN_BODY = JSON.createObjectNode()
            .put("source", "dps-stand-in-backend")
            .put("version", 1)
            .put("payload", "Synthetic stand-in payload");

    static Stream<Arguments> staticRoutes() {
        return Stream.of(
                Arguments.of("pull payload", "GET", "/transfer/pull", new byte[0], 200),
                Arguments.of("push accepts stand-in body", "POST", "/transfer/push",
                        BackendService.PAYLOAD.getBytes(StandardCharsets.UTF_8), 200),
                Arguments.of("binary push", "POST", "/transfer/push", new byte[]{0, 1, 127, -128, -1}, 200),
                Arguments.of("empty push", "POST", "/transfer/push", new byte[0], 200),
                Arguments.of("push rejects GET", "GET", "/transfer/push", new byte[0], 405),
                Arguments.of("pull rejects POST", "POST", "/transfer/pull", new byte[]{1}, 405),
                Arguments.of("push rejects PUT", "PUT", "/transfer/push", new byte[]{1}, 405),
                Arguments.of("pull rejects DELETE", "DELETE", "/transfer/pull", new byte[0], 405),
                Arguments.of("unknown route", "GET", "/transfer/other", new byte[0], 404));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("staticRoutes")
    void staticRoutesUseActualNetwork(String description, String method, String path, byte[] body,
                                     int expectedStatus) throws Exception {
        try (var routes = new StaticRoutes();
             var client = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT).build()) {
            var response = client.send(HttpRequest.newBuilder(routes.base.resolve(routes.base.getPath() + path))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/octet-stream")
                    .method(method, HttpRequest.BodyPublishers.ofByteArray(body)).build(),
                    HttpResponse.BodyHandlers.ofByteArray());

            assertEquals(expectedStatus, response.statusCode(), description);
            if (expectedStatus == 200 && method.equals("GET")) {
                assertEquals(STAND_IN_BODY, JSON.readTree(response.body()), "Stand-in pull response body");
                assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
            } else if (expectedStatus == 200) {
                assertArrayEquals(new byte[0], response.body(), "Push endpoint returns no payload");
            }
        }
    }

    @ParameterizedTest(name = "transfer base URL suffix ''{0}''")
    @ValueSource(strings = {"", "/", "///"})
    void transferEndpointsNormalizeTrailingSlashes(String suffix) {
        try (var backend = new BackendService("http://localhost:12345/nested/api" + suffix, 0)) {
            assertEquals(URI.create("http://localhost:12345/nested/api/transfer/pull"), backend.pullEndpoint());
            assertEquals(URI.create("http://localhost:12345/nested/api/transfer/push"), backend.pushEndpoint());
        }
    }

    @ParameterizedTest(name = "{0} consumes the complete binary HTTP response")
    @EnumSource(Direction.class)
    void transfersUseExpectedRequestAndWaitForEntireResponse(Direction direction) throws Exception {
        var requests = new LinkedBlockingQueue<Request>();
        var outcomes = new LinkedBlockingQueue<Outcome>();
        var prefixSent = new CountDownLatch(1);
        var releaseTail = new CountDownLatch(1);
        var callback = new CountDownLatch(1);
        var responseBody = new byte[256 * 1024];
        for (var i = 0; i < responseBody.length; i++) {
            responseBody[i] = (byte) i;
        }
        try (var http = new BackendEndpoint(exchange -> {
            requests.add(new Request(exchange.getRequestMethod(),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    exchange.getRequestBody().readAllBytes()));
            exchange.sendResponseHeaders(200, responseBody.length);
            exchange.getResponseBody().write(responseBody, 0, 1);
            exchange.getResponseBody().flush();
            prefixSent.countDown();
            awaitInHandler(releaseTail);
            exchange.getResponseBody().write(responseBody, 1, responseBody.length - 1);
        }); var backend = new BackendService(http.base.toString(), 0)) {
            backend.onCompleted(id -> {
                outcomes.add(new Outcome(id, null));
                callback.countDown();
            });
            backend.onErrored((id, failure) -> {
                outcomes.add(new Outcome(id, failure));
                callback.countDown();
            });
            try {
                backend.submit(new Job("binary-" + direction, direction, http.endpoint));
                await(prefixSent, "Response prefix was flushed");
                assertRequest(direction, take(requests));
                // Headers and a prefix are available, but the declared body is still incomplete.
                assertFalse(callback.await(200, TimeUnit.MILLISECONDS),
                        "No completion/error before the remaining response bytes are released");
            } finally {
                releaseTail.countDown();
            }
            var outcome = take(outcomes);
            assertEquals("binary-" + direction, outcome.id());
            assertNull(outcome.failure());
            backend.close();
            assertTrue(outcomes.isEmpty(), "Exactly one completion and no error");
            assertTrue(requests.isEmpty(), "Exactly one HTTP request");
        }
    }

    @ParameterizedTest(name = "{0} fails when the declared response body is truncated")
    @EnumSource(Direction.class)
    void truncatedResponseIsNotSuccessful(Direction direction) throws Exception {
        try (var http = new BackendEndpoint(exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(200, 1024);
            exchange.getResponseBody().write(1);
        }); var backend = new BackendService(http.base.toString(), 0)) {
            var outcomes = observe(backend);
            backend.submit(new Job("truncated", direction, http.endpoint));
            var outcome = take(outcomes);
            assertEquals("truncated", outcome.id());
            assertInstanceOf(IOException.class, outcome.failure());
            backend.close();
            assertTrue(outcomes.isEmpty(), "Truncated download reports only an error");
        }
    }

    static Stream<Arguments> unsuccessfulResponses() {
        return Stream.of(Direction.values()).flatMap(direction ->
                Stream.of(302, 400, 404, 500, 503).map(status -> Arguments.of(direction, status)));
    }

    @ParameterizedTest(name = "{0} HTTP {1} reports failure")
    @MethodSource("unsuccessfulResponses")
    void nonSuccessfulHttpStatusReportsError(Direction direction, int status) throws Exception {
        var requests = new LinkedBlockingQueue<Request>();
        try (var http = new BackendEndpoint(exchange -> {
            requests.add(new Request(exchange.getRequestMethod(),
                    exchange.getRequestHeaders().getFirst("Content-Type"),
                    exchange.getRequestBody().readAllBytes()));
            exchange.getResponseHeaders().set("Location", "/data");
            exchange.sendResponseHeaders(status, 3);
            exchange.getResponseBody().write(new byte[]{0, -1, 1});
        }); var backend = new BackendService(http.base.toString(), 0)) {
            var outcomes = observe(backend);
            backend.submit(new Job("status-" + status, direction, http.endpoint));
            var outcome = take(outcomes);
            assertEquals("status-" + status, outcome.id());
            assertInstanceOf(IOException.class, outcome.failure());
            assertEquals("Synthetic HTTP transfer returned " + status, outcome.failure().getMessage());
            assertRequest(direction, take(requests));
            backend.close();
            assertTrue(outcomes.isEmpty(), "Non-2xx reports one error, never completion");
            assertTrue(requests.isEmpty(), "Redirects are not followed");
        }
    }

    @Test
    void submittedFailureIsReportedAsErrorWithoutHttpOrCompletion() throws Exception {
        var requestCount = new AtomicInteger();
        try (var http = new BackendEndpoint(exchange -> {
            requestCount.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
        }); var backend = new BackendService(http.base.toString(), 0)) {
            var outcomes = observe(backend);
            backend.submitFailure("no-source", "synthetic missing address");
            var outcome = take(outcomes);
            assertEquals("no-source", outcome.id());
            assertInstanceOf(IllegalStateException.class, outcome.failure());
            assertEquals("synthetic missing address", outcome.failure().getMessage());
            backend.close();
            assertTrue(outcomes.isEmpty(), "Exactly one error, never completion");
            assertEquals(0, requestCount.get(), "A submitted failure performs no HTTP transfer");
            assertThrows(IllegalStateException.class, () -> backend.submitFailure("closed", "reason"));
        }
    }

    @Test
    void submitFailureRejectsInvalidArguments() {
        try (var backend = new BackendService("http://localhost:1", 0)) {
            assertThrows(IllegalArgumentException.class, () -> backend.submitFailure(null, "reason"));
            assertThrows(IllegalArgumentException.class, () -> backend.submitFailure(" ", "reason"));
            assertThrows(NullPointerException.class, () -> backend.submitFailure("id", null));
        }
    }

    @Test
    void completionListenerFailureIsForwardedAndThrowingErrorListenerAllowsRecovery() throws Exception {
        var listenerFailure = new IllegalStateException("synthetic completion listener failure");
        var completions = new LinkedBlockingQueue<String>();
        var errors = new LinkedBlockingQueue<Outcome>();
        try (var http = new BackendEndpoint(exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(200, -1);
        }); var backend = new BackendService(http.base.toString(), 0)) {
            backend.onCompleted(id -> {
                completions.add(id);
                if (id.equals("listener-failure")) {
                    throw listenerFailure;
                }
            });
            backend.onErrored((id, failure) -> {
                errors.add(new Outcome(id, failure));
                throw new IllegalStateException("synthetic error listener failure");
            });
            backend.submit(new Job("listener-failure", Direction.PUSH, http.endpoint));
            var reported = take(errors);
            assertEquals("listener-failure", reported.id());
            assertSame(listenerFailure, reported.failure(), "Original listener exception is forwarded unchanged");
            assertEquals("listener-failure", take(completions));

            backend.submit(new Job("later-success", Direction.PULL, http.endpoint));
            assertEquals("later-success", take(completions), "Worker processes a later accepted job");
            backend.close();
            assertTrue(completions.isEmpty());
            assertTrue(errors.isEmpty(), "Successful recovery reports no error");
        }
    }

    @Test
    void closeDrainsAcceptedWorkThenRejectsSubmissionsAndIsIdempotent() throws Exception {
        var firstRequest = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var closeStarted = new CountDownLatch(1);
        var requestCount = new AtomicInteger();
        var closer = Executors.newSingleThreadExecutor();
        try (var http = new BackendEndpoint(exchange -> {
            exchange.getRequestBody().readAllBytes();
            if (requestCount.incrementAndGet() == 1) {
                firstRequest.countDown();
                awaitInHandler(releaseFirst);
            }
            exchange.sendResponseHeaders(200, -1);
        }); var backend = new BackendService(http.base.toString(), 0)) {
            var outcomes = observe(backend);
            try {
                backend.submit(new Job("first", Direction.PUSH, http.endpoint));
                await(firstRequest, "First accepted job reached HTTP endpoint");
                backend.submit(new Job("queued", Direction.PULL, http.endpoint));
                var closing = closer.submit(() -> {
                    closeStarted.countDown();
                    backend.close();
                });
                await(closeStarted, "Close task started");
                assertThrows(TimeoutException.class, () -> closing.get(200, TimeUnit.MILLISECONDS),
                        "Close must not return while accepted HTTP work is blocked");
                releaseFirst.countDown();
                closing.get(10, TimeUnit.SECONDS);
                assertEquals(new Outcome("first", null), take(outcomes));
                assertEquals(new Outcome("queued", null), take(outcomes));
                assertEquals(2, requestCount.get(), "Both accepted jobs were drained");
                assertTrue(outcomes.isEmpty());

                assertThrows(IllegalStateException.class,
                        () -> backend.submit(new Job("rejected", Direction.PUSH, http.endpoint)));
                backend.close();
                backend.close();
                assertThrows(IllegalStateException.class,
                        () -> backend.submit(new Job("still-rejected", Direction.PULL, http.endpoint)));
                assertEquals(2, requestCount.get(), "Rejected jobs never reach HTTP");
                assertTrue(outcomes.isEmpty(), "Repeated close produces no callbacks");
            } finally {
                releaseFirst.countDown();
                shutdown(closer);
            }
        } finally {
            shutdown(closer);
        }
    }

    private static BlockingQueue<Outcome> observe(BackendService backend) {
        var outcomes = new LinkedBlockingQueue<Outcome>();
        backend.onCompleted(id -> outcomes.add(new Outcome(id, null)));
        backend.onErrored((id, error) -> outcomes.add(new Outcome(id, error)));
        return outcomes;
    }

    private static void assertRequest(Direction direction, Request request) {
        assertEquals(direction == Direction.PUSH ? "POST" : "GET", request.method());
        if (direction == Direction.PUSH) {
            assertEquals(STAND_IN_BODY, readJson(request.body()), "Push sends the stand-in body");
            assertEquals("application/json", request.contentType());
        } else {
            assertArrayEquals(new byte[0], request.body());
            assertNull(request.contentType(), "GET has no body content type");
        }
    }

    private static JsonNode readJson(byte[] body) {
        try {
            return JSON.readTree(body);
        } catch (IOException failure) {
            throw new AssertionError("Body is not valid JSON", failure);
        }
    }

    private static <T> T take(BlockingQueue<T> queue) throws InterruptedException {
        var value = queue.poll(10, TimeUnit.SECONDS);
        assertNotNull(value, "Timed out waiting for HTTP observation or backend callback");
        return value;
    }

    private static void await(CountDownLatch latch, String description) throws InterruptedException {
        assertTrue(latch.await(10, TimeUnit.SECONDS), description);
    }

    private static void awaitInHandler(CountDownLatch latch) throws IOException {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IOException("Timed out waiting for response release");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IOException("Response handler interrupted", failure);
        }
    }

    private static void shutdown(ExecutorService executor) throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "HTTP/close executor terminated");
        }
    }

    private record Request(String method, String contentType, byte[] body) {}

    private record Outcome(String id, Throwable failure) {}

    private static final class StaticRoutes implements AutoCloseable {
        private final JettyManager server = new JettyManager();
        private final URI base;

        private StaticRoutes() throws Exception {
            server.configureServer(0, "/nested/api");
            server.registerController(new TransferController());
            try {
                server.startServer().orElseThrow();
                base = URI.create("http://localhost:" + server.getLocalPort() + "/nested/api");
            } catch (Exception | Error failure) {
                try {
                    server.stopServer().orElseThrow();
                } catch (Exception cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
                throw failure;
            }
        }

        @Override
        public void close() throws Exception {
            server.stopServer().orElseThrow();
        }
    }

    private static final class BackendEndpoint implements AutoCloseable {
        private final HttpServer server;
        private final ExecutorService executor = Executors.newSingleThreadExecutor();
        private final BlockingQueue<Throwable> handlerFailures = new LinkedBlockingQueue<>();
        private final URI base;
        private final URI endpoint;

        private BackendEndpoint(HttpHandler handler) throws IOException {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.setExecutor(executor);
            server.createContext("/data", exchange -> {
                try (exchange) {
                    handler.handle(exchange);
                } catch (Throwable failure) {
                    handlerFailures.add(failure);
                }
            });
            try {
                server.start();
                base = URI.create("http://localhost:" + server.getAddress().getPort());
                endpoint = base.resolve("/data");
            } catch (RuntimeException | Error failure) {
                server.stop(0);
                executor.shutdownNow();
                throw failure;
            }
        }

        @Override
        public void close() throws InterruptedException {
            try {
                server.stop(0);
            } finally {
                shutdown(executor);
            }
            assertEquals(List.of(), List.copyOf(handlerFailures), "HTTP handler had no unexpected failures");
        }
    }
}

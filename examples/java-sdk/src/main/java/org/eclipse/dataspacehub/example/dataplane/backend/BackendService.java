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

package org.eclipse.dataspacehub.example.dataplane.backend;

import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Stand-in HTTP transfer backend as described in the example's README.
 *
 * <p>Endpoints use whatever scheme the configured transfer base URL has, which defaults to plain HTTP for local
 * development. The HTTP Transfer Profile requires HTTPS endpoints and rejection of non-HTTPS addresses; HTTPS is
 * enabled with the server's TLS configuration, and the signaling actions reject non-HTTPS addresses when configured.
 * Outgoing HTTPS requests use the JVM's default trust unless an {@link SSLContext} is supplied.
 */
public final class BackendService implements AutoCloseable {
    public static final String CONTENT_TYPE = "application/json";
    public static final String PAYLOAD =
            "{\"source\":\"dps-stand-in-backend\",\"version\":1,\"payload\":\"Synthetic stand-in payload\"}";

    public enum Direction { PUSH, PULL }

    public record Job(String id, Direction direction, URI endpoint) {}

    private final ExecutorService worker;
    private final HttpClient client;
    private final URI pullEndpoint;
    private final URI pushEndpoint;
    private final long delayMillis;
    private final Set<String> active = ConcurrentHashMap.newKeySet();
    private final System.Logger logger = System.getLogger(getClass().getName());
    private volatile Consumer<String> completed = id -> {
        throw new IllegalStateException("Completion listener not configured");
    };
    private volatile BiConsumer<String, Throwable> errored = (id, error) ->
            logger.log(System.Logger.Level.ERROR, "Error listener not configured for " + id);
    private boolean closed;

    public BackendService(String transferBaseUrl) {
        this(transferBaseUrl, 100);
    }

    public BackendService(String transferBaseUrl, long delayMillis) {
        this(transferBaseUrl, delayMillis, null);
    }

    /**
     * @param sslContext trust and key material for outgoing HTTPS requests, or {@code null} for the JVM default
     */
    public BackendService(String transferBaseUrl, long delayMillis, SSLContext sslContext) {
        if (delayMillis < 0) {
            throw new IllegalArgumentException("Delay must not be negative");
        }
        this.delayMillis = delayMillis;
        var base = transferBaseUrl.replaceAll("/+$", "");
        pullEndpoint = URI.create(base + "/transfer/pull");
        pushEndpoint = URI.create(base + "/transfer/push");
        var clientBuilder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10));
        if (sslContext != null) {
            clientBuilder.sslContext(sslContext);
        }
        client = clientBuilder.build();
        worker = Executors.newSingleThreadExecutor();
    }

    public URI pullEndpoint() {
        return pullEndpoint;
    }

    public URI pushEndpoint() {
        return pushEndpoint;
    }

    public void onCompleted(Consumer<String> listener) {
        completed = Objects.requireNonNull(listener);
    }

    public void onErrored(BiConsumer<String, Throwable> listener) {
        errored = Objects.requireNonNull(listener);
    }

    public synchronized void submit(Job job) {
        Objects.requireNonNull(job);
        if (job.id() == null || job.id().isBlank()) {
            throw new IllegalArgumentException("Missing transfer id");
        }
        Objects.requireNonNull(job.direction());
        Objects.requireNonNull(job.endpoint());
        var request = HttpRequest.newBuilder(job.endpoint()).timeout(Duration.ofSeconds(30));
        if (job.direction() == Direction.PUSH) {
            request.header("Content-Type", CONTENT_TYPE)
                    .POST(HttpRequest.BodyPublishers.ofString(PAYLOAD));
        } else {
            request.GET();
        }
        var httpRequest = request.build();
        if (closed) {
            throw new IllegalStateException("Backend is closed");
        }
        active.add(job.id());
        worker.execute(() -> transfer(job.id(), httpRequest));
    }

    /**
     * Cancels the transfer with the given ID. A transfer that has not sent its HTTP request yet is skipped; for a
     * transfer in progress, the request runs to its end. In both cases, no result is reported.
     *
     * @return whether an unfinished transfer was cancelled
     */
    public boolean cancel(String id) {
        return id != null && active.remove(id);
    }

    /**
     * Accepts a transfer that cannot be executed and reports it through the error listener, after the same delay as a
     * regular transfer, so that the accepting signaling request completes first.
     */
    public synchronized void submitFailure(String id, String reason) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Missing transfer id");
        }
        Objects.requireNonNull(reason);
        if (closed) {
            throw new IllegalStateException("Backend is closed");
        }
        active.add(id);
        worker.execute(() -> {
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                failUnlessCancelled(id, error);
                return;
            }
            failUnlessCancelled(id, new IllegalStateException(reason));
        });
    }

    private void transfer(String id, HttpRequest request) {
        try {
            // Simulate transfer latency before HTTP; this is NOT an SDK persistence or signaling ordering guarantee.
            Thread.sleep(delayMillis);
            if (!active.contains(id)) {
                return;
            }
            // The default discarding handler consumes the entire response, including downloaded pull data.
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("Synthetic HTTP transfer returned " + response.statusCode());
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            failUnlessCancelled(id, error);
            return;
        } catch (IOException error) {
            failUnlessCancelled(id, error);
            return;
        }
        if (!active.remove(id)) {
            return;
        }
        try {
            completed.accept(id);
        } catch (RuntimeException error) {
            logger.log(System.Logger.Level.ERROR, "Completion listener failed for " + id, error);
            reportFailure(id, error);
        }
    }

    private void failUnlessCancelled(String id, Throwable error) {
        if (active.remove(id)) {
            reportFailure(id, error);
        }
    }

    private void reportFailure(String id, Throwable error) {
        logger.log(System.Logger.Level.ERROR, "Asynchronous transfer failed for " + id, error);
        try {
            errored.accept(id, error);
        } catch (RuntimeException reportingError) {
            logger.log(System.Logger.Level.ERROR, "Error listener failed for " + id, reportingError);
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
        }
        try {
            worker.close();
        } finally {
            client.close();
        }
    }
}

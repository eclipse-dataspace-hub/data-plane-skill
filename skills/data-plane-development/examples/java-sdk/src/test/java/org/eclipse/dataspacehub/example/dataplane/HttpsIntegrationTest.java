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

import org.eclipse.dataspacehub.example.dataplane.api.TransferController;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService.Direction;
import org.eclipse.dataspacehub.example.dataplane.backend.BackendService.Job;
import org.eclipse.dataspacehub.example.dataplane.config.TlsConfiguration;
import org.eclipse.dataspacehub.example.dataplane.server.JettyManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Optional TLS for the data plane's HTTP server and outgoing transfers, using a self-signed certificate generated for
 * each test run.
 */
@Timeout(60)
@Tag("integration")
class HttpsIntegrationTest {
    // Synthetic password for a throwaway keystore created in a temporary directory.
    private static final String KEYSTORE_PASSWORD = "synthetic-test-keystore";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    @TempDir
    static Path tempDir;
    private static Path keystore;

    @BeforeAll
    static void createSelfSignedKeystore() throws Exception {
        keystore = tempDir.resolve("dataplane.p12");
        var keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
        var process = new ProcessBuilder(keytool, "-genkeypair", "-alias", "dataplane",
                "-keyalg", "EC", "-groupname", "secp256r1", "-validity", "1",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost,ip:127.0.0.1",
                "-storetype", "PKCS12", "-keystore", keystore.toString(),
                "-storepass", KEYSTORE_PASSWORD, "-keypass", KEYSTORE_PASSWORD)
                .redirectErrorStream(true).start();
        var output = new String(process.getInputStream().readAllBytes());
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "keytool finished");
        assertEquals(0, process.exitValue(), "keytool failed: " + output);
    }

    @ParameterizedTest(name = "{0} transfer over HTTPS completes")
    @EnumSource(Direction.class)
    void transfer_overHttps_shouldComplete(Direction direction) throws Exception {
        try (var server = new HttpsServer()) {
            var completed = new CompletableFuture<String>();
            try (var backend = new BackendService(server.base.toString(), 0,
                    trustingSslContext())) {
                backend.onCompleted(completed::complete);
                backend.onErrored((id, failure) -> completed.completeExceptionally(failure));
                var endpoint = direction == Direction.PULL ? backend.pullEndpoint() : backend.pushEndpoint();
                assertEquals("https", endpoint.getScheme());
                backend.submit(new Job("https-" + direction, direction, endpoint));
                assertEquals("https-" + direction, completed.get(20, TimeUnit.SECONDS));
            }
        }
    }

    @Test
    void server_plainHttpRequestWithTlsEnabled_shouldNotBeServed() throws Exception {
        try (var server = new HttpsServer(); var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port + "/api/transfer/pull"))
                    .timeout(REQUEST_TIMEOUT).GET().build();
            try {
                var response = client.send(request, HttpResponse.BodyHandlers.discarding());
                assertTrue(response.statusCode() >= 400, "Plain HTTP must not be served, got " + response.statusCode());
            } catch (IOException expected) {
                // The TLS connector may also close the connection.
            }
        }
    }

    private static TlsConfiguration tlsConfiguration() {
        return new TlsConfiguration(keystore, KEYSTORE_PASSWORD, "PKCS12");
    }

    private static SSLContext trustingSslContext() throws Exception {
        var store = KeyStore.getInstance("PKCS12");
        try (var in = Files.newInputStream(keystore)) {
            store.load(in, KEYSTORE_PASSWORD.toCharArray());
        }
        var trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        var context = SSLContext.getInstance("TLS");
        context.init(null, trust.getTrustManagers(), null);
        return context;
    }

    private static final class HttpsServer implements AutoCloseable {
        private final JettyManager server = new JettyManager();
        private final int port;
        private final URI base;

        private HttpsServer() throws Exception {
            server.configureServer(0, "/api", tlsConfiguration());
            server.registerController(new TransferController());
            try {
                server.startServer().orElseThrow();
                port = server.getLocalPort();
                base = URI.create("https://localhost:" + port + "/api");
            } catch (Exception | Error failure) {
                server.stopServer();
                throw failure;
            }
        }

        @Override
        public void close() throws Exception {
            server.stopServer().orElseThrow();
        }
    }
}

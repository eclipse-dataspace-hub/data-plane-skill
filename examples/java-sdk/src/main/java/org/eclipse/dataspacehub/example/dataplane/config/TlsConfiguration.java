package org.eclipse.dataspacehub.example.dataplane.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Optional TLS for the data plane's HTTP server (signaling and stand-in transfer endpoints).
 *
 * <p>Without {@value #KEYSTORE_PATH}, the server uses plain HTTP. Trust for outgoing HTTPS requests (transfers,
 * callbacks, OAuth) is not configured here; it uses the JVM's default truststore, which can be replaced with the
 * standard {@code javax.net.ssl.trustStore} system properties.
 */
public record TlsConfiguration(Path keystorePath, String keystorePassword, String keystoreType) {

    public static final String KEYSTORE_PATH = "dataplane.tls.keystore.path";
    public static final String KEYSTORE_PASSWORD = "dataplane.tls.keystore.password";
    public static final String KEYSTORE_TYPE = "dataplane.tls.keystore.type";
    private static final String DEFAULT_KEYSTORE_TYPE = "PKCS12";

    public static Optional<TlsConfiguration> from(ConfigProvider config) {
        var path = config.get(KEYSTORE_PATH);
        if (path == null || path.isBlank()) {
            return Optional.empty();
        }
        var keystore = Path.of(path);
        if (!Files.isReadable(keystore)) {
            throw new IllegalArgumentException("TLS keystore " + KEYSTORE_PATH + " is not a readable file: " + path);
        }
        var password = config.get(KEYSTORE_PASSWORD);
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("TLS requires " + KEYSTORE_PASSWORD + " when " + KEYSTORE_PATH + " is set");
        }
        var type = config.getOrDefault(KEYSTORE_TYPE, DEFAULT_KEYSTORE_TYPE);
        return Optional.of(new TlsConfiguration(keystore, password, type));
    }

    @Override
    public String toString() {
        return "TlsConfiguration[keystorePath=" + keystorePath + ", keystoreType=" + keystoreType + "]";
    }
}

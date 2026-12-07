package org.eclipse.dataspacehub.example.dataplane.config;

import java.net.URI;

/**
 * Whether received DataAddresses must use HTTPS endpoints, as the HTTP Transfer Profile requires.
 *
 * <p>Disabled by default so that local development and the pinned TCK, which uses plain-HTTP addresses, work without
 * certificates. Enable it outside local development.
 */
public final class HttpsRequirement {

    public static final String REQUIRE_HTTPS = "dataplane.transfer.require-https";

    private HttpsRequirement() {}

    public static boolean from(ConfigProvider config, String transferUrl) {
        var value = config.getOrDefault(REQUIRE_HTTPS, "false").trim();
        if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw new IllegalArgumentException(REQUIRE_HTTPS + " must be true or false, was: " + value);
        }
        var required = Boolean.parseBoolean(value);
        if (required && !"https".equalsIgnoreCase(URI.create(transferUrl).getScheme())) {
            throw new IllegalArgumentException(REQUIRE_HTTPS + " requires an HTTPS transfer URL"
                    + " (dataplane.transfer.url or dataplane.url), was: " + transferUrl);
        }
        return required;
    }
}

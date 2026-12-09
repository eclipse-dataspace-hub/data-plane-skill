package org.eclipse.dataspacehub.example.dataplane.config;

import org.eclipse.dataplane.domain.registration.AuthorizationProfile;

import java.net.URI;
import java.util.Locale;

public record OAuthConfiguration(String jwksUri, AuthorizationProfile authorizationProfile) {

    public static OAuthConfiguration from(ConfigProvider config) {
        var inboundJwks = endpoint(config, "dataplane.oauth2.jwks.uri");
        var tokenEndpoint = endpoint(config, "dataplane.oauth2.token.endpoint");
        var clientId = required(config, "dataplane.oauth2.client.id");
        var clientSecret = required(config, "dataplane.oauth2.client.secret");
        var advertisedJwks = endpoint(config, "dataplane.oauth2.advertised.jwks.uri");

        // The advertised profile tells control planes how to authenticate towards this data plane;
        // it is not used for outbound callbacks.
        var profile = new AuthorizationProfile("oauth2_client_credentials")
                .withAttribute("tokenEndpoint", tokenEndpoint)
                .withAttribute("clientId", clientId)
                .withAttribute("clientSecret", clientSecret)
                .withAttribute("jwksUri", advertisedJwks);
        return new OAuthConfiguration(inboundJwks, profile);
    }

    private static String required(ConfigProvider config, String key) {
        var value = config.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("OAuth authorization requires " + key + " ("
                    + key.toUpperCase(Locale.ROOT).replace('.', '_') + ")");
        }
        return value;
    }

    private static String endpoint(ConfigProvider config, String key) {
        var value = required(config, key);
        try {
            var uri = URI.create(value);
            var host = uri.getHost();
            var loopback = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)
                    || "[::1]".equals(host) || "::1".equals(host);
            var secure = "https".equalsIgnoreCase(uri.getScheme());
            var localHttp = "http".equalsIgnoreCase(uri.getScheme()) && loopback;
            if (host == null || uri.getUserInfo() != null || uri.getFragment() != null
                    || !(secure || localHttp)) {
                throw new IllegalArgumentException();
            }
            if (localHttp) {
                System.getLogger(OAuthConfiguration.class.getName()).log(System.Logger.Level.WARNING,
                        key + " uses development-only loopback HTTP; use HTTPS outside local tests");
            }
            return value;
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException("Invalid OAuth endpoint for " + key
                    + ": require an absolute HTTPS URL without user info or fragment"
                    + " (HTTP allowed only for localhost, 127.0.0.1 or ::1)");
        }
    }
}

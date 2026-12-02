package org.eclipse.dataspacehub.example.dataplane.fixtures;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.eclipse.dataplane.domain.registration.AuthorizationProfile;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Synthetic identities only; this is not a production authorization server. */
public final class OAuthTestAuthority {
    private final RSAKey key = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();

    public OAuthTestAuthority() throws Exception {
    }

    public String jwks() {
        return new JWKSet(key.toPublicJWK()).toString();
    }

    public String bearer(String subject, String audience) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("test-authority").subject(subject).audience(audience)
                        .issueTime(Date.from(now.minusSeconds(5)))
                        .expirationTime(Date.from(now.plusSeconds(600)))
                        .jwtID(UUID.randomUUID().toString()).build());
        jwt.sign(new RSASSASigner(key));
        return "Bearer " + jwt.serialize();
    }

    public void verify(String header, String subject, String audience) throws Exception {
        assertNotNull(header, "SDK callback must be authenticated");
        assertTrue(header.startsWith("Bearer "));
        var jwt = SignedJWT.parse(header.substring(7));
        assertTrue(jwt.verify(new RSASSAVerifier(key.toPublicJWK())));
        assertEquals(subject, jwt.getJWTClaimsSet().getSubject());
        assertEquals(List.of(audience), jwt.getJWTClaimsSet().getAudience());
        assertTrue(jwt.getJWTClaimsSet().getExpirationTime().after(new Date()));
    }

    public AuthorizationProfile profile(String base, String clientId, String secret) {
        return new AuthorizationProfile("oauth2_client_credentials")
                .withAttribute("tokenEndpoint", base + "/token")
                .withAttribute("clientId", clientId).withAttribute("clientSecret", secret)
                .withAttribute("jwksUri", base + "/jwks");
    }
}

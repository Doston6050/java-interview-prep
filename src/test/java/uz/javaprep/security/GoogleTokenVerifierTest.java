package uz.javaprep.security;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import uz.javaprep.config.GoogleProperties;
import uz.javaprep.exception.ApiException;

import java.time.Instant;
import java.util.Date;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GoogleTokenVerifierTest {

    private static final String CLIENT_ID = "test-client.apps.googleusercontent.com";

    private static RSAKey key;
    private static RSAKey otherKey;

    @BeforeAll
    static void keys() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("k1").generate();
        otherKey = new RSAKeyGenerator(2048).keyID("k1").generate();
    }

    private GoogleTokenVerifier verifier() throws Exception {
        return new GoogleTokenVerifier(CLIENT_ID, NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build());
    }

    private String token(RSAKey signingKey, Consumer<JWTClaimsSet.Builder> customizer) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .audience(CLIENT_ID)
                .subject("google-123")
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(600)))
                .claim("email", "Ali@Gmail.com")
                .claim("email_verified", true)
                .claim("name", "Ali Valiyev");
        customizer.accept(claims);
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").type(JOSEObjectType.JWT).build(), claims.build());
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }

    private void assertRejected(String token, HttpStatus status) throws Exception {
        GoogleTokenVerifier verifier = verifier();
        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(status);
    }

    @Test
    void validTokenReturnsIdentity() throws Exception {
        GoogleIdentity identity = verifier().verify(token(key, c -> { }));
        assertThat(identity.subject()).isEqualTo("google-123");
        assertThat(identity.email()).isEqualTo("Ali@Gmail.com");
        assertThat(identity.name()).isEqualTo("Ali Valiyev");
        assertThat(verifier().verify(token(key, c -> c.issuer("accounts.google.com").claim("email_verified", "true"))).subject())
                .isEqualTo("google-123");
    }

    @Test
    void audienceMismatchIsRejected() throws Exception {
        assertRejected(token(key, c -> c.audience("someone-else.apps.googleusercontent.com")), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void wrongIssuerIsRejected() throws Exception {
        assertRejected(token(key, c -> c.issuer("https://evil.example.com")), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        Instant past = Instant.now().minusSeconds(7200);
        assertRejected(token(key, c -> c.issueTime(Date.from(past)).expirationTime(Date.from(past.plusSeconds(600)))), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void foreignSignatureAndGarbageAreRejected() throws Exception {
        assertRejected(token(otherKey, c -> { }), HttpStatus.UNAUTHORIZED);
        assertRejected("not-a-jwt", HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unverifiedEmailIsRejected() throws Exception {
        assertRejected(token(key, c -> c.claim("email_verified", false)), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void disabledFeatureReturnsNotFound() {
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(new GoogleProperties(" "));
        assertThatThrownBy(() -> verifier.verify("anything"))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

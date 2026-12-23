package uz.javaprep.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import uz.javaprep.config.GoogleProperties;
import uz.javaprep.exception.ApiException;

import java.util.Collection;
import java.util.Set;

@Slf4j
@Component
public class GoogleTokenVerifier {

    static final String JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final String clientId;
    private final NimbusJwtDecoder decoder;

    @Autowired
    public GoogleTokenVerifier(GoogleProperties properties) {
        this(properties.clientId(), properties.enabled() ? NimbusJwtDecoder.withJwkSetUri(JWK_SET_URI).build() : null);
    }

    GoogleTokenVerifier(String clientId, NimbusJwtDecoder decoder) {
        this.clientId = clientId;
        this.decoder = decoder;
        if (decoder != null) {
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    new JwtTimestampValidator(),
                    new JwtClaimValidator<Object>(JwtClaimNames.ISS, iss -> iss != null && ISSUERS.contains(iss.toString())),
                    new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(clientId))));
        }
    }

    public GoogleIdentity verify(String idToken) {
        if (clientId == null || decoder == null) {
            throw ApiException.notFound("Google orqali kirish yoqilmagan");
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (BadJwtException e) {
            throw ApiException.unauthorized("Google tokeni yaroqsiz");
        } catch (JwtException e) {
            log.warn("Google token verification failed: {}", e.getMessage());
            throw ApiException.unavailable("Google bilan bog'lanib bo'lmadi. Birozdan keyin urinib ko'ring");
        }
        String email = jwt.getClaimAsString("email");
        if (jwt.getSubject() == null || email == null || email.isBlank()) {
            throw ApiException.unauthorized("Google tokeni yaroqsiz");
        }
        if (!"true".equalsIgnoreCase(String.valueOf(jwt.getClaims().get("email_verified")))) {
            throw ApiException.unauthorized("Google emailingiz tasdiqlanmagan");
        }
        return new GoogleIdentity(jwt.getSubject(), email, jwt.getClaimAsString("name"), jwt.getClaimAsString("picture"));
    }
}

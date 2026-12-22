package uz.javaprep.security;

import org.junit.jupiter.api.Test;
import uz.javaprep.config.JwtProperties;
import uz.javaprep.entity.Role;
import uz.javaprep.entity.User;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(new JwtProperties(null, Duration.ofMinutes(5), Duration.ofDays(1), null));

    @Test
    void createsAndParsesAccessToken() {
        User user = new User();
        user.setId(42L);
        user.setEmail("a@b.uz");
        user.setRole(Role.ADMIN);
        String token = jwtService.createAccessToken(user);
        AuthUser parsed = jwtService.parseAccessToken(token).orElseThrow();
        assertThat(parsed.id()).isEqualTo(42L);
        assertThat(parsed.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void rejectsTokenFromAnotherKey() {
        JwtService other = new JwtService(new JwtProperties(null, Duration.ofMinutes(5), Duration.ofDays(1), null));
        User user = new User();
        user.setId(1L);
        user.setEmail("a@b.uz");
        user.setRole(Role.USER);
        assertThat(jwtService.parseAccessToken(other.createAccessToken(user))).isEmpty();
        assertThat(jwtService.parseAccessToken("garbage")).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService shortLived = new JwtService(new JwtProperties(null, Duration.ofSeconds(-10), Duration.ofDays(1), null));
        User user = new User();
        user.setId(1L);
        user.setEmail("a@b.uz");
        user.setRole(Role.USER);
        assertThat(shortLived.parseAccessToken(shortLived.createAccessToken(user))).isEmpty();
    }
}

package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.config.PasswordResetProperties;
import uz.javaprep.entity.PasswordResetToken;
import uz.javaprep.entity.User;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.PasswordResetTokenRepository;
import uz.javaprep.repository.RefreshTokenRepository;
import uz.javaprep.repository.UserRepository;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration WINDOW = Duration.ofHours(1);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetProperties properties;
    private final PasswordResetMailer mailer;
    private final RequestRateLimiter rateLimiter;

    @Transactional
    public void requestReset(String rawEmail, String clientIp) {
        if (!rateLimiter.tryAcquire("reset-ip:" + clientIp, properties.perIpPerHour(), WINDOW)) {
            throw ApiException.tooManyRequests("Juda ko'p urinish. Birozdan keyin qayta urinib ko'ring");
        }
        String email = rawEmail.strip().toLowerCase(Locale.ROOT);
        if (!rateLimiter.tryAcquire("reset-email:" + email, properties.perEmailPerHour(), WINDOW)) {
            return;
        }
        userRepository.findByEmailIgnoreCase(email).filter(User::isEnabled).ifPresent(this::issue);
    }

    private void issue(User user) {
        tokenRepository.invalidateAllForUser(user.getId());
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(AuthService.hash(raw));
        token.setExpiresAt(Instant.now().plus(properties.tokenTtl()));
        tokenRepository.save(token);
        mailer.send(user.getEmail(), user.getFullName(), properties.baseUrl() + "/#/reset-password?token=" + raw);
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = tokenRepository.findByTokenHash(AuthService.hash(rawToken.strip()))
                .orElseThrow(() -> ApiException.badRequest("Havola yaroqsiz. Parolni tiklashni qaytadan so'rang"));
        if (token.isUsed()) {
            throw ApiException.badRequest("Bu havola allaqachon ishlatilgan. Kerak bo'lsa, yangisini so'rang");
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("Havola muddati tugagan. Parolni tiklashni qaytadan so'rang");
        }
        User user = token.getUser();
        if (!user.isEnabled()) {
            throw ApiException.forbidden("Foydalanuvchi bloklangan");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        token.setUsed(true);
        tokenRepository.invalidateAllForUser(user.getId());
        refreshTokenRepository.revokeAllForUser(user.getId());
    }
}

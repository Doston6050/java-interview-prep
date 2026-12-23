package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.config.JwtProperties;
import uz.javaprep.config.SessionProperties;
import uz.javaprep.dto.ChangePasswordRequest;
import uz.javaprep.dto.LoginRequest;
import uz.javaprep.dto.RegisterRequest;
import uz.javaprep.dto.TokenResponse;
import uz.javaprep.entity.RefreshToken;
import uz.javaprep.entity.Role;
import uz.javaprep.entity.User;
import uz.javaprep.exception.ApiException;
import uz.javaprep.mapper.UserMapper;
import uz.javaprep.repository.RefreshTokenRepository;
import uz.javaprep.repository.UserRepository;
import uz.javaprep.security.AuthUser;
import uz.javaprep.security.GoogleIdentity;
import uz.javaprep.security.GoogleTokenVerifier;
import uz.javaprep.security.JwtService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final UserMapper userMapper;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final SessionProperties sessionProperties;
    private final Clock clock;

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Bu email bilan foydalanuvchi allaqachon mavjud");
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().strip());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        user = userRepository.save(user);
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalize(request.email()))
                .orElseThrow(() -> ApiException.unauthorized("Email yoki parol noto'g'ri"));
        if (user.getPasswordHash() == null) {
            throw ApiException.badRequest("Bu akkaunt Google orqali ochilgan. \"Google orqali kirish\" tugmasidan foydalaning");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Email yoki parol noto'g'ri");
        }
        if (!user.isEnabled()) {
            throw ApiException.forbidden("Foydalanuvchi bloklangan");
        }
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse googleLogin(String credential) {
        GoogleIdentity identity = googleTokenVerifier.verify(credential);
        String email = normalize(identity.email());
        User user = userRepository.findByGoogleSub(identity.subject())
                .or(() -> userRepository.findByEmailIgnoreCase(email).map(existing -> link(existing, identity.subject())))
                .orElseGet(() -> createGoogleUser(identity, email));
        if (!user.isEnabled()) {
            throw ApiException.forbidden("Foydalanuvchi bloklangan");
        }
        if (user.getAvatarUrl() == null && isHttps(identity.picture())) {
            user.setAvatarUrl(identity.picture());
        }
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("Foydalanuvchi topilmadi"));
        if (user.getPasswordHash() != null) {
            if (request.currentPassword() == null || request.currentPassword().isEmpty()) {
                throw ApiException.badRequest("Joriy parolni kiriting");
            }
            if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                throw ApiException.badRequest("Joriy parol noto'g'ri");
            }
            if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
                throw ApiException.badRequest("Yangi parol joriy paroldan farq qilishi kerak");
            }
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllForUser(user.getId());
        return issueTokens(user);
    }

    private static boolean isHttps(String url) {
        return url != null && url.length() <= 1024 && url.startsWith("https://");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public TokenResponse refresh(String rawToken) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> ApiException.unauthorized("Refresh token yaroqsiz"));
        if (token.isRevoked()) {
            refreshTokenRepository.revokeAllForUser(token.getUser().getId());
            throw ApiException.unauthorized("Refresh token yaroqsiz");
        }
        Instant now = clock.instant();
        if (token.getExpiresAt().isBefore(now)) {
            throw ApiException.unauthorized("Refresh token muddati tugagan");
        }
        if (token.getLastActivityAt().plus(sessionProperties.idleTimeout()).isBefore(now)) {
            token.setRevoked(true);
            throw ApiException.unauthorized(idleMessage());
        }
        User user = token.getUser();
        if (!user.isEnabled()) {
            throw ApiException.forbidden("Foydalanuvchi bloklangan");
        }
        token.setRevoked(true);
        return issueTokens(user, token.getSessionId());
    }

    @Transactional
    public void recordActivity(AuthUser authUser) {
        if (authUser.sessionId() == null) {
            throw ApiException.unauthorized("Sessiya topilmadi. Qaytadan kiring");
        }
        Instant now = clock.instant();
        int updated = refreshTokenRepository.touchSession(authUser.sessionId(), authUser.id(), now,
                now.minus(sessionProperties.idleTimeout()));
        if (updated == 0) {
            throw ApiException.unauthorized(idleMessage());
        }
    }

    private String idleMessage() {
        return sessionProperties.idleTimeout().toMinutes() + " daqiqa harakat bo'lmagani uchun tizimdan chiqdingiz. Qaytadan kiring";
    }

    @Transactional
    public void logout(String rawToken) {
        refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(t -> t.setRevoked(true));
    }

    private User link(User user, String subject) {
        if (user.getGoogleSub() != null && !user.getGoogleSub().equals(subject)) {
            throw ApiException.conflict("Bu email boshqa Google akkauntiga bog'langan");
        }
        user.setGoogleSub(subject);
        return user;
    }

    private User createGoogleUser(GoogleIdentity identity, String email) {
        User user = new User();
        user.setEmail(email);
        user.setGoogleSub(identity.subject());
        if (isHttps(identity.picture())) {
            user.setAvatarUrl(identity.picture());
        }
        String name = identity.name() == null ? "" : identity.name().strip();
        user.setFullName(name.isEmpty() ? email.substring(0, email.indexOf('@') > 0 ? email.indexOf('@') : email.length()) : name);
        user.setRole(Role.USER);
        return userRepository.save(user);
    }

    private TokenResponse issueTokens(User user) {
        return issueTokens(user, UUID.randomUUID().toString());
    }

    private TokenResponse issueTokens(User user, String sessionId) {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setSessionId(sessionId);
        token.setLastActivityAt(now);
        token.setExpiresAt(now.plus(jwtProperties.refreshTtl()));
        refreshTokenRepository.save(token);
        return new TokenResponse(jwtService.createAccessToken(user, sessionId), raw, "Bearer", jwtService.accessTtlSeconds(), userMapper.toDto(user));
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}

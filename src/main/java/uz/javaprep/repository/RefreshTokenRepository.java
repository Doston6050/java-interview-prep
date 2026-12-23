package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.RefreshToken;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.user.id = :userId and t.revoked = false")
    int revokeAllForUser(Long userId);

    @Modifying
    @Query("""
            update RefreshToken t set t.lastActivityAt = :now
            where t.sessionId = :sessionId and t.user.id = :userId and t.revoked = false
              and t.expiresAt > :now and t.lastActivityAt > :idleSince
            """)
    int touchSession(String sessionId, Long userId, Instant now, Instant idleSince);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :before")
    int deleteExpired(Instant before);
}

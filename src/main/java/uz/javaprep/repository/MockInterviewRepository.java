package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.javaprep.entity.MockInterview;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MockInterviewRepository extends JpaRepository<MockInterview, Long> {

    Optional<MockInterview> findByIdAndUserId(Long id, Long userId);

    List<MockInterview> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndStatusAndFinishedAtGreaterThanEqual(Long userId, String status, Instant from);
}

package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.AnswerAttempt;

import java.sql.Date;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AnswerAttemptRepository extends JpaRepository<AnswerAttempt, Long> {

    List<AnswerAttempt> findTop20ByUserIdAndQuestionIdOrderByCreatedAtDesc(Long userId, Long questionId);

    Optional<AnswerAttempt> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    @Query("select coalesce(avg(a.score), 0) from AnswerAttempt a where a.user.id = :userId")
    double averageScore(Long userId);

    @Query(value = "select cast(created_at at time zone 'UTC' as date) as d, count(*), avg(score) from answer_attempt "
            + "where user_id = :userId and created_at >= :from group by d order by d", nativeQuery = true)
    List<Object[]> dailyActivity(Long userId, Instant from);

    @Query(value = "select distinct cast(created_at at time zone 'UTC' as date) from answer_attempt where user_id = :userId order by 1 desc limit 400", nativeQuery = true)
    List<Date> activeDays(Long userId);
}

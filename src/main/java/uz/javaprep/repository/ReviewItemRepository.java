package uz.javaprep.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.ReviewItem;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReviewItemRepository extends JpaRepository<ReviewItem, Long> {

    Optional<ReviewItem> findByUserIdAndQuestionId(Long userId, Long questionId);

    @Query("select r from ReviewItem r join fetch r.question q join fetch q.lesson l join fetch l.module "
            + "where r.user.id = :userId and r.dueAt <= :now order by r.dueAt asc")
    List<ReviewItem> findDue(Long userId, Instant now, Pageable pageable);

    long countByUserIdAndDueAtLessThanEqual(Long userId, Instant now);

    long countByUserIdAndAttemptsGreaterThan(Long userId, int attempts);

    List<ReviewItem> findByUserIdAndQuestionIdIn(Long userId, Collection<Long> questionIds);

    @Query("select count(r) from ReviewItem r where r.user.id = :userId and r.question.id in :questionIds and r.updatedAt >= :from")
    long countTouchedSince(Long userId, Collection<Long> questionIds, Instant from);

    long countByUserIdAndBestScoreGreaterThanEqual(Long userId, int score);

    @Query("select l.module.id, count(r), coalesce(avg(r.bestScore), 0), sum(case when r.bestScore >= 8 then 1 else 0 end) "
            + "from ReviewItem r join r.question q join q.lesson l where r.user.id = :userId and r.attempts > 0 group by l.module.id")
    List<Object[]> moduleProgress(Long userId);

    @Query("select q.lesson.id, count(r), coalesce(avg(r.bestScore), 0), sum(case when r.bestScore >= 8 then 1 else 0 end) "
            + "from ReviewItem r join r.question q where r.user.id = :userId and r.attempts > 0 and q.lesson.module.id = :moduleId group by q.lesson.id")
    List<Object[]> lessonProgress(Long userId, Long moduleId);

    @Query("select r.question.id, r.bestScore from ReviewItem r where r.user.id = :userId and r.attempts > 0 and r.question.lesson.id = :lessonId")
    List<Object[]> questionScores(Long userId, Long lessonId);
}

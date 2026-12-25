package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.QuizResult;

import java.util.List;
import java.util.Optional;

public interface QuizResultRepository extends JpaRepository<QuizResult, Long> {

    Optional<QuizResult> findByUserIdAndLessonId(Long userId, Long lessonId);

    long countByUserId(Long userId);

    @Query("select count(r) from QuizResult r where r.user.id = :userId and r.bestScore = r.total")
    long countPerfect(Long userId);

    @Query("select r.lesson.id from QuizResult r where r.user.id = :userId")
    List<Long> findLessonIdsByUserId(Long userId);
}

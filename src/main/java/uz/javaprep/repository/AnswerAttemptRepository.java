package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.javaprep.entity.AnswerAttempt;

import java.util.List;
import java.util.Optional;

public interface AnswerAttemptRepository extends JpaRepository<AnswerAttempt, Long> {

    List<AnswerAttempt> findTop20ByUserIdAndQuestionIdOrderByCreatedAtDesc(Long userId, Long questionId);

    Optional<AnswerAttempt> findByIdAndUserId(Long id, Long userId);
}

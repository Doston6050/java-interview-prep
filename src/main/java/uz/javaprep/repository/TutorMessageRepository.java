package uz.javaprep.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.TutorMessage;

import java.util.List;

public interface TutorMessageRepository extends JpaRepository<TutorMessage, Long> {

    List<TutorMessage> findByUserIdAndLessonIdOrderByCreatedAtDescIdDesc(Long userId, Long lessonId, Pageable pageable);

    @Modifying
    @Query("delete from TutorMessage m where m.user.id = :userId and m.lesson.id = :lessonId")
    int deleteByUserAndLesson(Long userId, Long lessonId);
}

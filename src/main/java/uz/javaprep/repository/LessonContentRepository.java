package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.LessonContent;

import java.util.List;
import java.util.Optional;

public interface LessonContentRepository extends JpaRepository<LessonContent, Long> {

    Optional<LessonContent> findByLessonId(Long lessonId);

    boolean existsByLessonId(Long lessonId);

    @Query("select l.id from Lesson l where not exists (select c.id from LessonContent c where c.lesson = l) order by l.module.orderNo, l.orderNo")
    List<Long> findLessonIdsWithoutContent();

    @Query("select c.lesson.id from LessonContent c")
    List<Long> findLessonIdsWithContent();
}

package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.Question;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    Optional<Question> findByLessonIdAndOrderNo(Long lessonId, Integer orderNo);

    List<Question> findAllByLessonIdOrderByOrderNoAsc(Long lessonId);

    long countByLessonId(Long lessonId);

    @Query("select q.lesson.id, count(q) from Question q where q.lesson.module.id = :moduleId group by q.lesson.id")
    List<Object[]> countGroupedByLessonForModule(Long moduleId);

    @Query("select q.lesson.module.id, count(q) from Question q group by q.lesson.module.id")
    List<Object[]> countGroupedByModule();

    @Query("select q.id from Question q where q.lesson.module.id = :moduleId")
    List<Long> findIdsByModuleId(Long moduleId);

    @Query("select q from Question q join fetch q.lesson l join fetch l.module where q.id in :ids")
    List<Question> findWithLessonByIdIn(Collection<Long> ids);

    @Query("select q from Question q join fetch q.lesson l join fetch l.module m where m.id = :moduleId order by l.orderNo, q.orderNo")
    List<Question> findWithLessonByModuleId(Long moduleId);

    @Query("select q from Question q join fetch q.lesson l join fetch l.module where l.id = :lessonId order by q.orderNo")
    List<Question> findWithLessonByLessonId(Long lessonId);

    @Query("select q.id from Question q")
    List<Long> findAllIds();
}

package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.Lesson;

import java.util.List;
import java.util.Optional;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    Optional<Lesson> findByModuleIdAndOrderNo(Long moduleId, Integer orderNo);

    List<Lesson> findAllByModuleIdOrderByOrderNoAsc(Long moduleId);

    long countByModuleId(Long moduleId);

    @Query("select l from Lesson l join fetch l.module m where m.orderNo = :moduleNo and l.orderNo = :lessonNo")
    Optional<Lesson> findByModuleOrderAndLessonOrder(Integer moduleNo, Integer lessonNo);

    @Query("select l from Lesson l join fetch l.module where l.id = :id")
    Optional<Lesson> findWithModule(Long id);

    @Query("select l from Lesson l join fetch l.module m order by m.orderNo, l.orderNo")
    List<Lesson> findAllOrdered();

    @Query("select l.module.id, count(l) from Lesson l group by l.module.id")
    List<Object[]> countGroupedByModule();
}

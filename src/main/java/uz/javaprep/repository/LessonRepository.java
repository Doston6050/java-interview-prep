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

    @Query("select l.module.id, count(l) from Lesson l group by l.module.id")
    List<Object[]> countGroupedByModule();
}

package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.javaprep.entity.CourseModule;

import java.util.List;
import java.util.Optional;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {

    Optional<CourseModule> findByCode(String code);

    List<CourseModule> findAllByOrderByOrderNoAsc();
}

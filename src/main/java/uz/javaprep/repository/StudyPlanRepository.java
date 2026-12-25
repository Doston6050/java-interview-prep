package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.javaprep.entity.StudyPlan;

import java.util.Optional;

public interface StudyPlanRepository extends JpaRepository<StudyPlan, Long> {

    Optional<StudyPlan> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}

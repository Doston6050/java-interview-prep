package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import uz.javaprep.entity.AiUsage;

import java.time.LocalDate;
import java.util.Optional;

public interface AiUsageRepository extends JpaRepository<AiUsage, Long> {

    Optional<AiUsage> findByUserIdAndUsageDate(Long userId, LocalDate usageDate);

    @Modifying
    @Query(value = """
            insert into ai_usage (user_id, usage_date, request_count) values (:userId, :date, 1)
            on conflict (user_id, usage_date) do update set request_count = ai_usage.request_count + 1
            """, nativeQuery = true)
    void increment(Long userId, LocalDate date);
}

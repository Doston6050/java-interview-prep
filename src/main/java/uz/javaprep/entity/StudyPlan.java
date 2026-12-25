package uz.javaprep.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "study_plan")
public class StudyPlan extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "interview_date", nullable = false)
    private LocalDate interviewDate;

    @Column(name = "daily_minutes", nullable = false)
    private Integer dailyMinutes;

    @Column(name = "skip_days", nullable = false, length = 80)
    private String skipDays = "";

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "day_date")
    private LocalDate dayDate;

    @Column(name = "day_lessons", nullable = false)
    private String dayLessons = "";

    @Column(nullable = false)
    private Integer carried = 0;
}

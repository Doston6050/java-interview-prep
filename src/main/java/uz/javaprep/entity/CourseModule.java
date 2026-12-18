package uz.javaprep.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "course_module")
public class CourseModule extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String code;

    @Column(name = "order_no", nullable = false)
    private Integer orderNo;

    @Column(nullable = false)
    private String title;

    @Column(name = "source_file", nullable = false)
    private String sourceFile;
}

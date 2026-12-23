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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lesson_content")
public class LessonContent extends BaseEntity {

    public static final String STATUS_GENERATED = "GENERATED";
    public static final String STATUS_EDITED = "EDITED";
    public static final String STATUS_IMPORTED = "IMPORTED";

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false, unique = true)
    private Lesson lesson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String blocks;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(length = 50)
    private String provider;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(nullable = false)
    private Integer version = 1;

    @Column(name = "edited_by_admin", nullable = false)
    private boolean editedByAdmin;

    @Column(name = "source_hash", length = 64)
    private String sourceHash;
}

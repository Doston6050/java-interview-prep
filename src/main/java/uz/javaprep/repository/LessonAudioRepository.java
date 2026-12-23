package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.javaprep.entity.LessonAudio;

import java.util.Optional;

public interface LessonAudioRepository extends JpaRepository<LessonAudio, Long> {

    Optional<LessonAudio> findByLessonIdAndVoice(Long lessonId, String voice);
}

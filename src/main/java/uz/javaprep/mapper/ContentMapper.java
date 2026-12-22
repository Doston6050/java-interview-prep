package uz.javaprep.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import uz.javaprep.dto.QuestionDetailDto;
import uz.javaprep.dto.QuestionDto;
import uz.javaprep.entity.Question;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ContentMapper {

    QuestionDto toDto(Question question);

    List<QuestionDto> toDtos(List<Question> questions);

    @Mapping(target = "lessonId", source = "lesson.id")
    @Mapping(target = "lessonTitle", source = "lesson.title")
    @Mapping(target = "moduleId", source = "lesson.module.id")
    @Mapping(target = "moduleTitle", source = "lesson.module.title")
    QuestionDetailDto toDetail(Question question);
}

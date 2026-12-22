package uz.javaprep.mapper;

import org.mapstruct.Mapper;
import uz.javaprep.dto.UserDto;
import uz.javaprep.entity.User;

@Mapper(componentModel = "spring")
public interface UserMapper {

    UserDto toDto(User user);
}

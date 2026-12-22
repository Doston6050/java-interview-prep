package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.dto.UserDto;
import uz.javaprep.entity.User;
import uz.javaprep.exception.ApiException;
import uz.javaprep.mapper.UserMapper;
import uz.javaprep.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public UserDto getById(Long id) {
        return userMapper.toDto(getEntity(id));
    }

    @Transactional(readOnly = true)
    public User getEntity(Long id) {
        return userRepository.findById(id).orElseThrow(() -> ApiException.notFound("Foydalanuvchi topilmadi"));
    }
}

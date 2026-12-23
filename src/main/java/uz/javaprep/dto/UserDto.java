package uz.javaprep.dto;

import uz.javaprep.entity.Role;

public record UserDto(Long id, String email, String fullName, Role role, String avatarUrl) {
}

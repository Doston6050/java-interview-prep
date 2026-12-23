package uz.javaprep.dto;

import uz.javaprep.entity.Role;

import java.time.Instant;

public record ProfileDto(Long id, String email, String fullName, String avatarUrl, Role role, Instant createdAt,
                         boolean hasPassword, boolean googleLinked) {
}

package uz.javaprep.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import uz.javaprep.entity.Role;

import java.util.List;

public record AuthUser(Long id, String email, Role role, String sessionId) {

    public AuthUser(Long id, String email, Role role) {
        this(id, email, role, null);
    }

    public List<GrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}

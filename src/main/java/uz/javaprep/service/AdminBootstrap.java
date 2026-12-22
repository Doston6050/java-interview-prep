package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.config.AdminProperties;
import uz.javaprep.entity.Role;
import uz.javaprep.entity.User;
import uz.javaprep.repository.UserRepository;

import java.util.Locale;

@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (properties.email() == null || properties.email().isBlank() || properties.password() == null || properties.password().isBlank()) {
            return;
        }
        String email = properties.email().strip().toLowerCase(Locale.ROOT);
        User admin = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (admin == null) {
            admin = new User();
            admin.setEmail(email);
            admin.setFullName(properties.fullName() == null || properties.fullName().isBlank() ? "Admin" : properties.fullName());
            admin.setPasswordHash(passwordEncoder.encode(properties.password()));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            log.info("Admin user created: {}", email);
        } else if (admin.getRole() != Role.ADMIN) {
            admin.setRole(Role.ADMIN);
            log.info("User promoted to admin: {}", email);
        }
    }
}

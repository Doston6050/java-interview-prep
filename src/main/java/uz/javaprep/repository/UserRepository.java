package uz.javaprep.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.javaprep.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByGoogleSub(String googleSub);
}

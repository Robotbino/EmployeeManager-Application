package io.github.robotbino.employeemanager.auth;


import org.springframework.data.jpa.repository.JpaRepository;



import java.util.Optional;

public interface AuthRepository extends JpaRepository<AuthUser,Integer> {

    Optional<AuthUser> findByEmail(String email);

    boolean existsByEmail(String email);
}

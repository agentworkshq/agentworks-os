package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    // Native on purpose: a soft-deleted account still occupies its address in the unique constraint.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM USERS WHERE EMAIL = :email)", nativeQuery = true)
    boolean isEmailTaken(@Param("email") String email);
}

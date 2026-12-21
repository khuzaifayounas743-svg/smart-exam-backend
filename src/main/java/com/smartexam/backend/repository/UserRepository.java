package com.smartexam.backend.repository;

import com.smartexam.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.university WHERE u.id = :id")
    Optional<User> findWithUniversityById(@Param("id") Long id);
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    long countByRoleAndStatus(User.Role role, User.Status status);
    java.util.List<User> findByUniversity_Id(Long universityId);
    long countByUniversity_Id(Long universityId);
    long countByUniversity_IdAndRoleAndStatus(Long universityId, User.Role role, User.Status status);
}

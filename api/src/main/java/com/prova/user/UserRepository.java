package com.prova.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByAppleSubAndDeletedAtIsNull(String appleSub);

    @Query("select u from User u where lower(u.email) = lower(?1) and u.deletedAt is null")
    Optional<User> findActiveByEmail(String email);
}

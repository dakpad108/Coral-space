package com.coralspace.service;

import com.coralspace.model.Reef;
import com.coralspace.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ReefRepository extends JpaRepository<Reef, Long> {
    Optional<Reef> findByJoinCode(String joinCode);
    boolean existsByName(String name);

    @Query("SELECT r FROM Reef r JOIN r.members m WHERE m = :user")
    List<Reef> findByMember(User user);

    List<Reef> findByOwner(User owner);
    List<Reef> findByIsPublicTrue();
}

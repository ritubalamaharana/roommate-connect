package com.roommateconnect.repository;

import com.roommateconnect.entity.RoommatePreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoommatePreferenceRepository extends JpaRepository<RoommatePreference, Long> {

    Optional<RoommatePreference> findByUserId(Long userId);

    List<RoommatePreference> findByUserIdIn(Collection<Long> userIds);
}
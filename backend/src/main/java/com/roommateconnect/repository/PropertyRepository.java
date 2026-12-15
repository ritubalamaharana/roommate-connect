package com.roommateconnect.repository;

import com.roommateconnect.entity.Property;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PropertyRepository extends JpaRepository<Property, Long> {

    Optional<Property> findByIdAndDeletedAtIsNull(Long id);

    List<Property> findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long ownerId);
}
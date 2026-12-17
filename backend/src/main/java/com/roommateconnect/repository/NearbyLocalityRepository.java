package com.roommateconnect.repository;

import com.roommateconnect.entity.NearbyLocality;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NearbyLocalityRepository extends JpaRepository<NearbyLocality, Long> {

    List<NearbyLocality> findByCityIgnoreCase(String city);
}
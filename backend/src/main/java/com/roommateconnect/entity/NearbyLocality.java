package com.roommateconnect.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "nearby_localities",
        uniqueConstraints = @UniqueConstraint(name = "uk_nearby", columnNames = {"city", "locality", "nearby_locality"}),
        indexes = @Index(name = "idx_nearby_city", columnList = "city")
)
@Getter
@Setter
@NoArgsConstructor
public class NearbyLocality {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, length = 150)
    private String locality;

    @Column(name = "nearby_locality", nullable = false, length = 150)
    private String nearbyLocality;
}
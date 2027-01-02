package com.roommateconnect.repository;

import com.roommateconnect.entity.Amenity;
import com.roommateconnect.entity.Property;
import com.roommateconnect.entity.PropertyType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PropertyRepository extends JpaRepository<Property, Long> {

    Optional<Property> findByIdAndDeletedAtIsNull(Long id);

    List<Property> findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long ownerId);

    @Query("""
            select p from Property p
            where p.deletedAt is null
              and p.availabilityStatus = com.roommateconnect.entity.AvailabilityStatus.AVAILABLE
              and p.verificationStatus <> com.roommateconnect.entity.VerificationStatus.REJECTED
              and p.owner.accountStatus = com.roommateconnect.entity.AccountStatus.ACTIVE
              and (:viewerId is null or not exists (
                    select 1 from UserBlock b
                    where (b.blocker.id = :viewerId and b.blocked = p.owner)
                       or (b.blocked.id = :viewerId and b.blocker = p.owner)))
              and (:city is null or p.city = :city)
              and (:locality is null or p.locality = :locality)
              and (:propertyType is null or p.propertyType = :propertyType)
              and (:availableBy is null or p.availableFrom is null or p.availableFrom <= :availableBy)
              and (
                    ((:minRent is null or p.monthlyRent >= :minRent)
                      and (:maxRent is null or p.monthlyRent <= :maxRent))
                    or exists (
                        select 1 from Room r
                        where r.property = p
                          and r.status = com.roommateconnect.entity.RoomStatus.AVAILABLE
                          and (:minRent is null or r.monthlyRentPerBed >= :minRent)
                          and (:maxRent is null or r.monthlyRentPerBed <= :maxRent))
                  )
              and (:amenityCount = 0 or (
                    select count(distinct am) from Property p2 join p2.amenities am
                    where p2.id = p.id and am in :amenities) = :amenityCount)
            """)
    Page<Property> search(@Param("viewerId") Long viewerId,
                          @Param("city") String city,
                          @Param("locality") String locality,
                          @Param("propertyType") PropertyType propertyType,
                          @Param("availableBy") LocalDate availableBy,
                          @Param("minRent") BigDecimal minRent,
                          @Param("maxRent") BigDecimal maxRent,
                          @Param("amenities") List<Amenity> amenities,
                          @Param("amenityCount") long amenityCount,
                          Pageable pageable);
}
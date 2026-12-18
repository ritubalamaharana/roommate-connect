package com.roommateconnect.repository;

import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.Role;
import com.roommateconnect.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminUserRepository extends JpaRepository<User, Long> {

    @Query("""
            select u from User u
            where (:status is null or u.accountStatus = :status)
              and (:pattern is null or lower(u.email) like :pattern or lower(u.fullName) like :pattern)
              and (:role is null or exists (select 1 from UserRole r where r.user = u and r.role = :role))
            """)
    Page<User> adminSearch(@Param("status") AccountStatus status,
                           @Param("pattern") String pattern,
                           @Param("role") Role role,
                           Pageable pageable);

    long countByAccountStatus(AccountStatus status);
}
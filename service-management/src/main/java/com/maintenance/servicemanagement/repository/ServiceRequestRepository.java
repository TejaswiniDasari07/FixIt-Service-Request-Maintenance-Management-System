package com.maintenance.servicemanagement.repository;

import com.maintenance.servicemanagement.entity.ServiceRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ServiceRequestRepository
        extends JpaRepository<ServiceRequest, Long> {

    boolean existsByTechnicianId(Long technicianId);

    boolean existsByTechnicianIdAndStatusNotIgnoreCase(Long technicianId, String status);

    boolean existsByTechnicianIdAndStatusNotIn(Long technicianId, Collection<String> statuses);

    long countByTechnicianIdAndStatusNotIn(Long technicianId, Collection<String> statuses);

    long countByTechnicianIdAndStatusIgnoreCase(Long technicianId, String status);

    List<ServiceRequest> findByCreatedById(Long userId);

    @Query("SELECT sr FROM ServiceRequest sr WHERE sr.technician.user.id = :userId")
    List<ServiceRequest> findByAssignedTechnicianUserId(@Param("userId") Long userId);

    @Query("""
            SELECT sr FROM ServiceRequest sr
            WHERE (:start IS NULL OR sr.createdAt >= :start)
              AND (:end IS NULL OR sr.createdAt <= :end)
            ORDER BY sr.createdAt DESC
            """)
    List<ServiceRequest> findWithinRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );
}

package com.maintenance.servicemanagement.repository;

import com.maintenance.servicemanagement.entity.ServiceRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ServiceRequestRepository
        extends JpaRepository<ServiceRequest, Long> {

    boolean existsByTechnicianId(Long technicianId);

    boolean existsByTechnicianIdAndStatusNotIgnoreCase(Long technicianId, String status);

    long countByTechnicianIdAndStatusNotIgnoreCase(Long technicianId, String status);
}

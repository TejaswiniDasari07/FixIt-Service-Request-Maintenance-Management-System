package com.maintenance.servicemanagement.repository;

import com.maintenance.servicemanagement.entity.AiClassificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AiClassificationLogRepository extends JpaRepository<AiClassificationLog, Long> {

    @Query("""
            SELECT l FROM AiClassificationLog l
            WHERE (:start IS NULL OR l.createdAt >= :start)
              AND (:end IS NULL OR l.createdAt <= :end)
            ORDER BY l.createdAt DESC
            """)
    List<AiClassificationLog> findWithinRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );
}

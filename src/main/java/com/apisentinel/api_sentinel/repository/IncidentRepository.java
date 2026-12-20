package com.apisentinel.api_sentinel.repository;

import com.apisentinel.api_sentinel.entity.Incident;
import com.apisentinel.api_sentinel.entity.IncidentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Incident i WHERE i.api.id = :apiId AND i.status = com.apisentinel.api_sentinel.entity.IncidentStatus.OPEN")
    Optional<Incident> findOpenByApiIdForUpdate(@Param("apiId") Long apiId);

    @Query(value = "SELECT i FROM Incident i JOIN FETCH i.api a WHERE (:status IS NULL OR i.status = :status) AND (:apiId IS NULL OR a.id = :apiId)",
           countQuery = "SELECT COUNT(i) FROM Incident i WHERE (:status IS NULL OR i.status = :status) AND (:apiId IS NULL OR i.api.id = :apiId)")
    Page<Incident> searchAll(@Param("status") IncidentStatus status, @Param("apiId") Long apiId, Pageable pageable);

    @Query(value = "SELECT i FROM Incident i JOIN FETCH i.api a WHERE a.owner.id = :ownerId AND (:status IS NULL OR i.status = :status) AND (:apiId IS NULL OR a.id = :apiId)",
           countQuery = "SELECT COUNT(i) FROM Incident i WHERE i.api.owner.id = :ownerId AND (:status IS NULL OR i.status = :status) AND (:apiId IS NULL OR i.api.id = :apiId)")
    Page<Incident> searchByOwner(@Param("ownerId") Long ownerId, @Param("status") IncidentStatus status, @Param("apiId") Long apiId, Pageable pageable);

    @Query("SELECT i FROM Incident i JOIN FETCH i.api a WHERE i.id = :id")
    Optional<Incident> findByIdWithApi(@Param("id") Long id);

    @Query("SELECT i FROM Incident i JOIN FETCH i.api a WHERE i.id = :id AND a.owner.id = :ownerId")
    Optional<Incident> findByIdAndOwnerId(@Param("id") Long id, @Param("ownerId") Long ownerId);

    long countByStatus(IncidentStatus status);

    @Query("SELECT COUNT(i) FROM Incident i WHERE i.status = :status AND i.api.owner.id = :ownerId")
    long countByStatusAndOwnerId(@Param("status") IncidentStatus status, @Param("ownerId") Long ownerId);
}

package com.apisentinel.api_sentinel.repository;

import com.apisentinel.api_sentinel.entity.ApiStatus;
import com.apisentinel.api_sentinel.entity.MonitoredApi;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MonitoredApiRepository extends JpaRepository<MonitoredApi, Long> {

    @Query("SELECT a FROM MonitoredApi a WHERE a.archived = false")
    Page<MonitoredApi> findAllActive(Pageable pageable);

    @Query("SELECT a FROM MonitoredApi a WHERE a.archived = false AND a.owner.id = :ownerId")
    Page<MonitoredApi> findAllActiveByOwnerId(@Param("ownerId") Long ownerId, Pageable pageable);

    @Query("SELECT a FROM MonitoredApi a WHERE a.id = :id AND a.archived = false")
    Optional<MonitoredApi> findActiveById(@Param("id") Long id);

    @Query("SELECT a FROM MonitoredApi a WHERE a.id = :id AND a.archived = false AND a.owner.id = :ownerId")
    Optional<MonitoredApi> findActiveByIdAndOwnerId(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM MonitoredApi a WHERE a.id = :id AND a.archived = false")
    Optional<MonitoredApi> findActiveByIdForUpdate(@Param("id") Long id);

    @Query("SELECT a.id FROM MonitoredApi a WHERE a.enabled = true AND a.archived = false AND a.nextCheckAt <= :now ORDER BY a.nextCheckAt ASC")
    List<Long> findDueEnabledIds(@Param("now") Instant now, Pageable pageable);

    long countByArchivedFalse();
    long countByArchivedFalseAndEnabledFalse();
    long countByArchivedFalseAndEnabledTrueAndLastStatus(ApiStatus status);

    long countByArchivedFalseAndOwnerId(Long ownerId);
    long countByArchivedFalseAndOwnerIdAndEnabledFalse(Long ownerId);
    long countByArchivedFalseAndOwnerIdAndEnabledTrueAndLastStatus(Long ownerId, ApiStatus status);
}

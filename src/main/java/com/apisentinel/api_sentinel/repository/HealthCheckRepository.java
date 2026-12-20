package com.apisentinel.api_sentinel.repository;

import com.apisentinel.api_sentinel.entity.HealthCheck;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HealthCheckRepository extends JpaRepository<HealthCheck, Long> {
    Page<HealthCheck> findByApiIdOrderByCheckedAtDesc(Long apiId, Pageable pageable);
}

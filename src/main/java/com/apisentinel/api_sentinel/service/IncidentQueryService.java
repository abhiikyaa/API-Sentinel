package com.apisentinel.api_sentinel.service;

import com.apisentinel.api_sentinel.dto.IncidentResponse;
import com.apisentinel.api_sentinel.dto.PageResponse;
import com.apisentinel.api_sentinel.entity.Incident;
import com.apisentinel.api_sentinel.entity.IncidentStatus;
import com.apisentinel.api_sentinel.exception.ResourceNotFoundException;
import com.apisentinel.api_sentinel.mapper.ApiMapper;
import com.apisentinel.api_sentinel.repository.IncidentRepository;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final IncidentRepository incidentRepository;

    public IncidentQueryService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> list(SentinelUserDetails actor,
                                               IncidentStatus status,
                                               Long apiId,
                                               int page,
                                               int size) {
        int clampedSize = size <= 0 ? 20 : Math.min(size, MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampedSize, Sort.by(Sort.Direction.DESC, "startedAt"));
        Page<Incident> incidents = actor.isAdmin()
                ? incidentRepository.searchAll(status, apiId, pageable)
                : incidentRepository.searchByOwner(actor.getId(), status, apiId, pageable);
        return PageResponse.from(incidents.map(ApiMapper::toIncidentResponse));
    }

    @Transactional(readOnly = true)
    public IncidentResponse get(SentinelUserDetails actor, Long id) {
        Incident incident = (actor.isAdmin()
                ? incidentRepository.findByIdWithApi(id)
                : incidentRepository.findByIdAndOwnerId(id, actor.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));
        return ApiMapper.toIncidentResponse(incident);
    }
}

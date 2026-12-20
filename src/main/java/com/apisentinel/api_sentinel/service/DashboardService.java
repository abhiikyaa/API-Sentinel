package com.apisentinel.api_sentinel.service;

import com.apisentinel.api_sentinel.dto.DashboardSummaryResponse;
import com.apisentinel.api_sentinel.entity.ApiStatus;
import com.apisentinel.api_sentinel.entity.IncidentStatus;
import com.apisentinel.api_sentinel.repository.IncidentRepository;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final MonitoredApiRepository apiRepository;
    private final IncidentRepository incidentRepository;

    public DashboardService(MonitoredApiRepository apiRepository, IncidentRepository incidentRepository) {
        this.apiRepository = apiRepository;
        this.incidentRepository = incidentRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary(SentinelUserDetails actor) {
        if (actor.isAdmin()) {
            return new DashboardSummaryResponse(
                    apiRepository.countByArchivedFalse(),
                    apiRepository.countByArchivedFalseAndEnabledTrueAndLastStatus(ApiStatus.HEALTHY),
                    apiRepository.countByArchivedFalseAndEnabledTrueAndLastStatus(ApiStatus.UNHEALTHY),
                    apiRepository.countByArchivedFalseAndEnabledTrueAndLastStatus(ApiStatus.UNKNOWN),
                    apiRepository.countByArchivedFalseAndEnabledFalse(),
                    incidentRepository.countByStatus(IncidentStatus.OPEN),
                    incidentRepository.countByStatus(IncidentStatus.RESOLVED)
            );
        }
        Long ownerId = actor.getId();
        return new DashboardSummaryResponse(
                apiRepository.countByArchivedFalseAndOwnerId(ownerId),
                apiRepository.countByArchivedFalseAndOwnerIdAndEnabledTrueAndLastStatus(ownerId, ApiStatus.HEALTHY),
                apiRepository.countByArchivedFalseAndOwnerIdAndEnabledTrueAndLastStatus(ownerId, ApiStatus.UNHEALTHY),
                apiRepository.countByArchivedFalseAndOwnerIdAndEnabledTrueAndLastStatus(ownerId, ApiStatus.UNKNOWN),
                apiRepository.countByArchivedFalseAndOwnerIdAndEnabledFalse(ownerId),
                incidentRepository.countByStatusAndOwnerId(IncidentStatus.OPEN, ownerId),
                incidentRepository.countByStatusAndOwnerId(IncidentStatus.RESOLVED, ownerId)
        );
    }
}

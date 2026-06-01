package com.example.travelagent.service;

import com.example.travelagent.aop.LogExecution;
import com.example.travelagent.cache.HotDestinationCacheService;
import com.example.travelagent.dto.DestinationResponse;
import com.example.travelagent.mapper.DestinationMapper;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DestinationService {

    private final DestinationMapper destinationMapper;
    private final HotDestinationCacheService hotDestinationCacheService;

    public DestinationService(DestinationMapper destinationMapper, HotDestinationCacheService hotDestinationCacheService) {
        this.destinationMapper = destinationMapper;
        this.hotDestinationCacheService = hotDestinationCacheService;
    }

    @LogExecution
    public List<DestinationResponse> listDestinations() {
        return destinationMapper.findAll()
                .stream()
                .map(DestinationResponse::from)
                .collect(Collectors.toList());
    }

    @LogExecution
    public List<DestinationResponse> listHotDestinations(int size) {
        return hotDestinationCacheService.listHotDestinations(size)
                .stream()
                .map(DestinationResponse::from)
                .collect(Collectors.toList());
    }

    public void rebuildHotDestinations() {
        hotDestinationCacheService.rebuildHotDestinations();
    }
}


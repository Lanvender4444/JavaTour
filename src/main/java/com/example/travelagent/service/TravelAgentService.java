package com.example.travelagent.service;

import com.example.travelagent.aop.LogExecution;
import com.example.travelagent.dto.CreateTravelPlanRequest;
import com.example.travelagent.dto.DestinationResponse;
import com.example.travelagent.dto.ItineraryDayResponse;
import com.example.travelagent.dto.TravelPlanResponse;
import com.example.travelagent.entity.Destination;
import com.example.travelagent.entity.TravelPlan;
import com.example.travelagent.exception.BusinessException;
import com.example.travelagent.mapper.DestinationMapper;
import com.example.travelagent.mapper.TravelPlanMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TravelAgentService {

    private final DestinationMapper destinationMapper;
    private final TravelPlanMapper travelPlanMapper;
    private final DeepSeekMcpAgentService deepSeekMcpAgentService;
    private final ObjectMapper objectMapper;

    public TravelAgentService(
            DestinationMapper destinationMapper,
            TravelPlanMapper travelPlanMapper,
            DeepSeekMcpAgentService deepSeekMcpAgentService,
            ObjectMapper objectMapper
    ) {
        this.destinationMapper = destinationMapper;
        this.travelPlanMapper = travelPlanMapper;
        this.deepSeekMcpAgentService = deepSeekMcpAgentService;
        this.objectMapper = objectMapper;
    }

    @LogExecution
    @Transactional(rollbackFor = Exception.class)
    public TravelPlanResponse createPlan(CreateTravelPlanRequest request) {
        Destination destination = destinationMapper.findByCityCode(request.destinationCode().toUpperCase(Locale.ROOT));
        if (destination == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Destination not found: " + request.destinationCode());
        }

        TravelPlanAgentResult agentResult = deepSeekMcpAgentService.createPlan(
                destination,
                request.days(),
                request.budgetLevel(),
                request.interests()
        );
        BigDecimal estimatedBudget = agentResult.estimatedBudget();
        List<ItineraryDayResponse> itinerary = agentResult.itinerary();

        TravelPlan plan = new TravelPlan();
        plan.setDestinationId(destination.getId());
        plan.setTitle(destination.getCityName() + " " + request.days() + "-day travel plan");
        plan.setDays(request.days());
        plan.setBudgetLevel(agentResult.budgetLevel());
        plan.setEstimatedBudget(estimatedBudget);
        plan.setItineraryJson(toJson(itinerary));
        travelPlanMapper.insert(plan);

        TravelPlan saved = travelPlanMapper.findById(plan.getId());
        return toResponse(saved, destination, itinerary);
    }

    @LogExecution
    public TravelPlanResponse getPlan(Long id) {
        TravelPlan plan = travelPlanMapper.findById(id);
        if (plan == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Travel plan not found: " + id);
        }

        Destination destination = destinationMapper.findById(plan.getDestinationId());
        if (destination == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Destination not found for plan: " + id);
        }

        return toResponse(plan, destination, fromJson(plan.getItineraryJson()));
    }

    private TravelPlanResponse toResponse(
            TravelPlan plan,
            Destination destination,
            List<ItineraryDayResponse> itinerary
    ) {
        return new TravelPlanResponse(
                plan.getId(),
                DestinationResponse.from(destination),
                plan.getTitle(),
                plan.getDays(),
                plan.getBudgetLevel(),
                plan.getEstimatedBudget(),
                itinerary,
                plan.getCreatedAt()
        );
    }

    private String toJson(List<ItineraryDayResponse> itinerary) {
        try {
            return objectMapper.writeValueAsString(itinerary);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to serialize itinerary");
        }
    }

    private List<ItineraryDayResponse> fromJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<ItineraryDayResponse>>() {
            });
        } catch (JsonProcessingException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to parse itinerary");
        }
    }
}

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
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TravelAgentService {

    private final DestinationMapper destinationMapper;
    private final TravelPlanMapper travelPlanMapper;
    private final ObjectMapper objectMapper;

    public TravelAgentService(
            DestinationMapper destinationMapper,
            TravelPlanMapper travelPlanMapper,
            ObjectMapper objectMapper
    ) {
        this.destinationMapper = destinationMapper;
        this.travelPlanMapper = travelPlanMapper;
        this.objectMapper = objectMapper;
    }

    @LogExecution
    @Transactional(rollbackFor = Exception.class) // 原子性
    public TravelPlanResponse createPlan(CreateTravelPlanRequest request) {
        Destination destination = destinationMapper.findByCityCode(request.destinationCode().toUpperCase(Locale.ROOT));
        if (destination == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Destination not found: " + request.destinationCode());
        }



        String budgetLevel = normalizeBudgetLevel(request.budgetLevel());
        List<String> interests = normalizeInterests(request.interests(), destination.getTags());

        // 可用LLM 替换
        // 行程单列表
        List<ItineraryDayResponse> itinerary = buildItinerary(destination, request.days(), interests);
        // budget 算法
        BigDecimal estimatedBudget = estimateBudget(destination, request.days(), budgetLevel);

        // 赋值
        TravelPlan plan = new TravelPlan();
        plan.setDestinationId(destination.getId());
        plan.setTitle(destination.getCityName() + " " + request.days() + "-day travel plan");
        plan.setDays(request.days());
        plan.setBudgetLevel(budgetLevel);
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
        // 404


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


    // 可以通过 MCP 格式 调用最新最in的deepseek接口 lol
    private List<ItineraryDayResponse> buildItinerary(Destination destination, int days, List<String> interests) {
        List<String> destinationTags = Arrays.stream(destination.getTags().split(","))
                .map(String::trim)
                .filter(tag -> !tag.isBlank())
                .collect(Collectors.toList());

        List<ItineraryDayResponse> itinerary = new ArrayList<>();
        for (int day = 1; day <= days; day++) {
            String interest = interests.get((day - 1) % interests.size());
            String cityTag = destinationTags.get((day - 1) % destinationTags.size());
            List<String> activities = List.of(
                    "Morning: explore " + destination.getCityName() + " through " + cityTag,
                    "Afternoon: personalized " + interest + " route",
                    "Evening: local food and relaxed city walk"
            );
            itinerary.add(new ItineraryDayResponse(day, "Day " + day + " - " + interest, activities));
        }
        return itinerary;
    }


    // 同理 MCP 化
    private BigDecimal estimateBudget(Destination destination, int days, String budgetLevel) {
        BigDecimal multiplier = switch (budgetLevel) {
            case "BUDGET" -> new BigDecimal("0.75");
            case "LUXURY" -> new BigDecimal("1.80");
            default -> BigDecimal.ONE;
        };
        return destination.getBaseDailyBudget()
                .multiply(BigDecimal.valueOf(days))
                .multiply(multiplier)
                .setScale(2, RoundingMode.HALF_UP);
    }


    // 数据清洗 MCP 化
    private String normalizeBudgetLevel(String budgetLevel) {
        String normalized = budgetLevel.toUpperCase(Locale.ROOT);
        if (!List.of("BUDGET", "STANDARD", "LUXURY").contains(normalized)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "budgetLevel must be BUDGET, STANDARD, or LUXURY");
        }
        return normalized;
    }

    // 可以 MCP 

    private List<String> normalizeInterests(List<String> interests, String destinationTags) {
        if (interests != null && !interests.isEmpty()) {
            List<String> cleaned = interests.stream()
                    .map(String::trim)
                    .filter(interest -> !interest.isBlank())
                    .collect(Collectors.toList());
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        return Arrays.stream(destinationTags.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isBlank())
                .collect(Collectors.toList());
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

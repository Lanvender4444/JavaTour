package com.example.travelagent.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record TravelPlanResponse(
        Long id,
        DestinationResponse destination,
        String title,
        Integer days,
        String budgetLevel,
        BigDecimal estimatedBudget,
        List<ItineraryDayResponse> itinerary,
        LocalDateTime createdAt
) {
}


package com.example.travelagent.service;

import com.example.travelagent.dto.ItineraryDayResponse;
import java.math.BigDecimal;
import java.util.List;

public record TravelPlanAgentResult(
        String budgetLevel,
        List<String> interests,
        BigDecimal estimatedBudget,
        List<ItineraryDayResponse> itinerary
) {
}

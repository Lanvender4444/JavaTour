package com.example.travelagent.dto;

import java.util.List;

public record ItineraryDayResponse(
        Integer day,
        String theme,
        List<String> activities
) {
}


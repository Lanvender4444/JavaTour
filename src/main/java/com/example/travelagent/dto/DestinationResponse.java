package com.example.travelagent.dto;

import com.example.travelagent.entity.Destination;
import java.math.BigDecimal;

public record DestinationResponse(
        Long id,
        String cityCode,
        String cityName,
        String country,
        String bestSeason,
        String tags,
        BigDecimal baseDailyBudget,
        Integer popularityScore
) {

    public static DestinationResponse from(Destination destination) {
        return new DestinationResponse(
                destination.getId(),
                destination.getCityCode(),
                destination.getCityName(),
                destination.getCountry(),
                destination.getBestSeason(),
                destination.getTags(),
                destination.getBaseDailyBudget(),
                destination.getPopularityScore()
        );
    }
}


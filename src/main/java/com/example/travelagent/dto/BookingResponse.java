package com.example.travelagent.dto;

import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long userId,
        Long planId,
        String destinationCity,
        String status,
        LocalDateTime createdAt
) {
}


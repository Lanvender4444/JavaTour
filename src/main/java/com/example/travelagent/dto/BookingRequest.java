package com.example.travelagent.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public record BookingRequest(
        @NotNull Long userId,
        @NotNull Long planId,
        @NotBlank String contactName,
        @NotBlank String contactPhone
) {
}


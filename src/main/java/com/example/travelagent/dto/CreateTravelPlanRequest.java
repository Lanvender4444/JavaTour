package com.example.travelagent.dto;

import java.util.List;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public record CreateTravelPlanRequest(
        @NotBlank String destinationCode,
        @NotNull @Min(1) @Max(14) Integer days,
        @NotBlank String budgetLevel,
        @Size(max = 5) List<String> interests
) {
}


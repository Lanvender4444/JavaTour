package com.example.travelagent.controller;

import com.example.travelagent.common.ApiResponse;
import com.example.travelagent.dto.CreateTravelPlanRequest;
import com.example.travelagent.dto.TravelPlanResponse;
import com.example.travelagent.service.TravelAgentService;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/travel-plans")
public class TravelPlanController {

    private final TravelAgentService travelAgentService;

    public TravelPlanController(TravelAgentService travelAgentService) {
        this.travelAgentService = travelAgentService;
    }

    @PostMapping
    public ApiResponse<TravelPlanResponse> createPlan(@Valid @RequestBody CreateTravelPlanRequest request) {
        return ApiResponse.success(travelAgentService.createPlan(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<TravelPlanResponse> getPlan(@PathVariable Long id) {
        return ApiResponse.success(travelAgentService.getPlan(id));
    }
}


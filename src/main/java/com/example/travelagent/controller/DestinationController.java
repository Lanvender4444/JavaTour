package com.example.travelagent.controller;

import com.example.travelagent.common.ApiResponse;
import com.example.travelagent.dto.DestinationResponse;
import com.example.travelagent.service.DestinationService;
import java.util.List;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/destinations")
public class DestinationController {

    private final DestinationService destinationService;

    public DestinationController(DestinationService destinationService) {
        this.destinationService = destinationService;
    }

    @GetMapping
    public ApiResponse<List<DestinationResponse>> listDestinations() {
        return ApiResponse.success(destinationService.listDestinations());
    }
    
    @GetMapping("/hot")
    public ApiResponse<List<DestinationResponse>> listHotDestinations(
            @RequestParam(defaultValue = "10") @Min(1) @Max(20) int size
    ) {
        return ApiResponse.success(destinationService.listHotDestinations(size));
    }
    
    @PostMapping("/hot/rebuild")
    public ApiResponse<Void> rebuildHotDestinations() {
        destinationService.rebuildHotDestinations();
        return ApiResponse.success(null);
    }
}


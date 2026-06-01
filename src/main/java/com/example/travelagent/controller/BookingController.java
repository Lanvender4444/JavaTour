package com.example.travelagent.controller;

import com.example.travelagent.common.ApiResponse;
import com.example.travelagent.dto.BookingRequest;
import com.example.travelagent.dto.BookingResponse;
import com.example.travelagent.service.BookingService;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ApiResponse<BookingResponse> createBooking(@Valid @RequestBody BookingRequest request) {
        return ApiResponse.success(bookingService.createBooking(request));
    }
}


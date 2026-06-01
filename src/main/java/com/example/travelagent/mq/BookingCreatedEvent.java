package com.example.travelagent.mq;

import java.time.LocalDateTime;

public class BookingCreatedEvent {

    private Long bookingId;
    private Long userId;
    private Long planId;
    private String destinationCity;
    private LocalDateTime createdAt;

    public BookingCreatedEvent() {
    }

    public BookingCreatedEvent(Long bookingId, Long userId, Long planId, String destinationCity, LocalDateTime createdAt) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.planId = planId;
        this.destinationCity = destinationCity;
        this.createdAt = createdAt;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public String getDestinationCity() {
        return destinationCity;
    }

    public void setDestinationCity(String destinationCity) {
        this.destinationCity = destinationCity;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}


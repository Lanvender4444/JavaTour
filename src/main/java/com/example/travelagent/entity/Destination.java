package com.example.travelagent.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Destination {

    private Long id;
    private String cityCode;
    private String cityName;
    private String country;
    private String bestSeason;
    private String tags;
    private BigDecimal baseDailyBudget;
    private Integer popularityScore;
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCityCode() {
        return cityCode;
    }

    public void setCityCode(String cityCode) {
        this.cityCode = cityCode;
    }

    public String getCityName() {
        return cityName;
    }

    public void setCityName(String cityName) {
        this.cityName = cityName;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getBestSeason() {
        return bestSeason;
    }

    public void setBestSeason(String bestSeason) {
        this.bestSeason = bestSeason;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public BigDecimal getBaseDailyBudget() {
        return baseDailyBudget;
    }

    public void setBaseDailyBudget(BigDecimal baseDailyBudget) {
        this.baseDailyBudget = baseDailyBudget;
    }

    public Integer getPopularityScore() {
        return popularityScore;
    }

    public void setPopularityScore(Integer popularityScore) {
        this.popularityScore = popularityScore;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}


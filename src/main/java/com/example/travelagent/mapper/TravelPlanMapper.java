package com.example.travelagent.mapper;

import com.example.travelagent.entity.TravelPlan;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TravelPlanMapper {

    @Insert("""
            INSERT INTO travel_plan (
                destination_id, title, days, budget_level, estimated_budget, itinerary_json, created_at
            )
            VALUES (
                #{destinationId}, #{title}, #{days}, #{budgetLevel}, #{estimatedBudget}, #{itineraryJson}, NOW()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TravelPlan plan);

    @Select("""
            SELECT id, destination_id, title, days, budget_level, estimated_budget, itinerary_json, created_at
            FROM travel_plan
            WHERE id = #{id}
            """)
    TravelPlan findById(@Param("id") Long id);
}


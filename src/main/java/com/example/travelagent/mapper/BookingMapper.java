package com.example.travelagent.mapper;

import com.example.travelagent.entity.Booking;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BookingMapper {

    @Select("""
            SELECT COUNT(1)
            FROM booking
            WHERE user_id = #{userId}
              AND plan_id = #{planId}
            """)
    int countByUserAndPlan(@Param("userId") Long userId, @Param("planId") Long planId);

    @Insert("""
            INSERT INTO booking (
                user_id, plan_id, contact_name, contact_phone, status, created_at, updated_at
            )
            VALUES (
                #{userId}, #{planId}, #{contactName}, #{contactPhone}, #{status}, NOW(), NOW()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Booking booking);

    @Select("""
            SELECT id, user_id, plan_id, contact_name, contact_phone, status, created_at, updated_at
            FROM booking
            WHERE id = #{id}
            """)
    Booking findById(@Param("id") Long id);
}


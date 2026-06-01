package com.example.travelagent.mapper;

import com.example.travelagent.entity.Destination;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface DestinationMapper {

    @Select("""
            SELECT id, city_code, city_name, country, best_season, tags,
                   base_daily_budget, popularity_score, created_at
            FROM destination
            ORDER BY popularity_score DESC, id ASC
            """)
    List<Destination> findAll();

    @Select("""
            SELECT id, city_code, city_name, country, best_season, tags,
                   base_daily_budget, popularity_score, created_at
            FROM destination
            WHERE city_code = #{cityCode}
            """)
    Destination findByCityCode(@Param("cityCode") String cityCode);

    @Select("""
            SELECT id, city_code, city_name, country, best_season, tags,
                   base_daily_budget, popularity_score, created_at
            FROM destination
            WHERE id = #{id}
            """)
    Destination findById(@Param("id") Long id);

    @Update("""
            UPDATE destination
            SET popularity_score = popularity_score + #{delta}
            WHERE id = #{id}
            """)
    int increasePopularity(@Param("id") Long id, @Param("delta") int delta);
}


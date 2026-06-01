package com.example.travelagent.cache;

import com.example.travelagent.entity.Destination;
import com.example.travelagent.mapper.DestinationMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class HotDestinationCacheService {

    private final StringRedisTemplate redisTemplate;
    private final DestinationMapper destinationMapper;
    private final String hotDestinationKey;

    public HotDestinationCacheService(
            StringRedisTemplate redisTemplate,
            DestinationMapper destinationMapper,
            @Value("${travel-agent.redis.hot-destination-key}") String hotDestinationKey
    ) {
        this.redisTemplate = redisTemplate;
        this.destinationMapper = destinationMapper;
        this.hotDestinationKey = hotDestinationKey;
    }

    public List<Destination> listHotDestinations(int size) {
        Set<String> cityCodes = redisTemplate.opsForZSet().reverseRange(hotDestinationKey, 0, size - 1);
        if (cityCodes == null || cityCodes.isEmpty()) {
            rebuildHotDestinations();
            cityCodes = redisTemplate.opsForZSet().reverseRange(hotDestinationKey, 0, size - 1);
        }

        List<Destination> destinations = new ArrayList<>();
        if (cityCodes == null) {
            return destinations;
        }

        for (String cityCode : cityCodes) {
            Destination destination = destinationMapper.findByCityCode(cityCode);
            if (destination != null) {
                destinations.add(destination);
            }
        }
        return destinations;
    }

    public void rebuildHotDestinations() {
        redisTemplate.delete(hotDestinationKey);
        for (Destination destination : destinationMapper.findAll()) {
            redisTemplate.opsForZSet().add(
                    hotDestinationKey,
                    destination.getCityCode(),
                    destination.getPopularityScore()
            );
        }
    }

    public void increaseHotScore(String cityCode, double delta) {
        redisTemplate.opsForZSet().incrementScore(hotDestinationKey, cityCode, delta);
    }
}


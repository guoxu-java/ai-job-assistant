package org.example;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;

@Service
public class RedisService {

    private final StringRedisTemplate redis;

    public RedisService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public String get(String key) {
        try {
            return redis.opsForValue().get(key);
        } catch (Exception e) {
            return null;
        }
    }

    public void set(String key, String value, long seconds) {
        try {
            redis.opsForValue().set(key, value, Duration.ofSeconds(seconds));
        } catch (Exception e) {
        }
    }
}
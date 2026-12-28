package com.mahra.search.application;

import com.mahra.search.application.SearchViews.SearchHit;
import com.mahra.search.domain.SearchRepository;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/** Per-user "recently viewed" list kept in Redis (convenience data, not a source of truth). */
@Service
public class RecentlyViewedService {
    private static final int MAX = 20;
    private static final Duration TTL = Duration.ofDays(30);

    private final StringRedisTemplate redis;
    private final SearchRepository repository;
    private final SearchService search;

    RecentlyViewedService(StringRedisTemplate redis, SearchRepository repository, SearchService search) {
        this.redis = redis;
        this.repository = repository;
        this.search = search;
    }

    public void record(UUID userId, UUID listingId) {
        if (!repository.isIndexed(listingId)) {
            throw new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found.");
        }
        String key = key(userId);
        redis.opsForList().remove(key, 0, listingId.toString());
        redis.opsForList().leftPush(key, listingId.toString());
        redis.opsForList().trim(key, 0, MAX - 1);
        redis.expire(key, TTL);
    }

    public List<SearchHit> list(UUID userId) {
        List<String> raw = redis.opsForList().range(key(userId), 0, MAX - 1);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return search.byIdsInOrder(raw.stream().map(UUID::fromString).toList());
    }

    private static String key(UUID userId) {
        return "mahra:recent:" + userId;
    }
}

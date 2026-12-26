package com.mahra.shared.config;

import com.mahra.shared.infrastructure.MahraProperties;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;

/** Explicit cache policies: every named cache gets its own TTL from configuration; nulls are never cached. */
@Configuration
@EnableCaching
class CacheConfig {

    @Bean
    RedisCacheManagerBuilderCustomizer cachePolicies(MahraProperties props) {
        return builder -> {
            builder.cacheDefaults(base(props.cache().defaultTtl()));
            props.cache().policies().forEach((name, ttl) -> builder.withCacheConfiguration(name, base(ttl)));
        };
    }

    private static RedisCacheConfiguration base(java.time.Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl).disableCachingNullValues().prefixCacheNameWith("mahra:");
    }
}

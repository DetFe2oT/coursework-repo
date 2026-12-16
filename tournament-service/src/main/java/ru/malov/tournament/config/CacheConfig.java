package ru.malov.tournament.config;

import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import ru.malov.tournament.dto.MatchResponse;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    public static final String BRACKETS = "brackets";

    @Bean
    RedisCacheManagerBuilderCustomizer bracketCacheCustomizer() {
        var serializer = new JacksonJsonRedisSerializer<>(MatchResponse[].class);
        var config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofSeconds(30))
                .disableCachingNullValues()
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));
        return builder -> builder.withCacheConfiguration(BRACKETS, config).enableStatistics();
    }

    @Override
    public CacheErrorHandler errorHandler() {
        // Недоступность Redis не должна мешать чтению и записи в PostgreSQL.
        return new LoggingCacheErrorHandler();
    }
}

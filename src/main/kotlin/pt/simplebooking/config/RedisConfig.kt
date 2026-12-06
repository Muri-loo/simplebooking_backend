package pt.simplebooking.config

import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.cache.RedisCacheConfiguration
import org.springframework.data.redis.cache.RedisCacheManager
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair
import java.time.Duration

@Configuration
class RedisConfig {

    private val logger = AppLogger.getLogger(RedisConfig::class.java)

    @Bean
    fun cacheManager(
        connectionFactory: RedisConnectionFactory
    ): RedisCacheManager =
        RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(
                RedisCacheConfiguration.defaultCacheConfig()
                    .entryTtl(Duration.ofHours(1))
                    .serializeValuesWith(
                        SerializationPair.fromSerializer(
                            GenericJacksonJsonRedisSerializer.create { serializer ->
                                serializer
                                    .enableSpringCacheNullValueSupport()
                                    .enableUnsafeDefaultTyping()
                                    .customize { mapper ->
                                        mapper.findAndAddModules()
                                    }
                            }
                        )
                    )
            )
            .build()

    @Bean
    fun redisConnectionCheck(
        connectionFactory: RedisConnectionFactory,
    ) = ApplicationRunner {
        try {
            connectionFactory.connection.use { connection ->
                val response = connection.ping()
                logger.info("Redis connection successful: {}", response)
            }
        } catch (exception: DataAccessException) {
            logger.error("Redis connection failed: {}", exception.message, exception)
        }
    }
}

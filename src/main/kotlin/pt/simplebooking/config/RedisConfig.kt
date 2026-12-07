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
                    .entryTtl(Duration.ofHours(CACHE_TTL_HOURS))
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
                logger.info(REDIS_CONNECTION_SUCCESSFUL_LOG, response)
            }
        } catch (exception: DataAccessException) {
            logger.error(REDIS_CONNECTION_FAILED_LOG, exception.message, exception)
        }
    }

    private companion object {
        const val CACHE_TTL_HOURS = 24L
        const val REDIS_CONNECTION_SUCCESSFUL_LOG = "Redis connection successful: {}"
        const val REDIS_CONNECTION_FAILED_LOG = "Redis connection failed: {}"
    }
}

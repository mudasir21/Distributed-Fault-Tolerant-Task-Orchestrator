package com.orchestrator.config;

import com.orchestrator.worker.TaskStreamListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.data.redis.stream.Subscription;

import java.time.Duration;
import java.util.concurrent.Executors;

@Configuration
@Slf4j
public class RedisConfig {

    @Value("${orchestrator.stream.name}")
    private String streamName;

    @Value("${orchestrator.stream.group}")
    private String consumerGroup;

    @Value("${orchestrator.worker.consumer-name}")
    private String consumerName;

    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }

    @Bean
    public Subscription taskStreamSubscription(
            RedisConnectionFactory connectionFactory,
            TaskStreamListener listener,
            StringRedisTemplate redisTemplate) {

        // Ensure the stream and consumer group exist
        try {
            redisTemplate.opsForStream().createGroup(streamName, ReadOffset.from("0"), consumerGroup);
            log.info("Created consumer group '{}' on stream '{}'", consumerGroup, streamName);
        } catch (Exception e) {
            log.debug("Consumer group '{}' already exists or stream not yet created: {}", consumerGroup, e.getMessage());
        }

        var options = StreamMessageListenerContainer
                .StreamMessageListenerContainerOptions.builder()
                .pollTimeout(Duration.ofSeconds(2))
                .batchSize(10)
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .build();

        var container = StreamMessageListenerContainer.create(connectionFactory, options);

        Subscription subscription = container.receive(
                Consumer.from(consumerGroup, consumerName),
                StreamOffset.create(streamName, ReadOffset.lastConsumed()),
                listener
        );

        container.start();
        log.info("Started Redis Stream listener: consumer='{}', group='{}', stream='{}'",
                consumerName, consumerGroup, streamName);

        return subscription;
    }
}

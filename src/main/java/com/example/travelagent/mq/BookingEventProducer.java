package com.example.travelagent.mq;

import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class BookingEventProducer {

    private static final Logger log = LoggerFactory.getLogger(BookingEventProducer.class);

    private final RocketMQTemplate rocketMQTemplate;
    private final String topic;

    public BookingEventProducer(
            RocketMQTemplate rocketMQTemplate,
            @Value("${travel-agent.mq.booking-topic}") String topic
    ) {
        this.rocketMQTemplate = rocketMQTemplate;
        this.topic = topic;
    }

    public void sendBookingCreated(BookingCreatedEvent event) {
        rocketMQTemplate.convertAndSend(topic, event);
        log.info("Sent booking event. bookingId={}, topic={}", event.getBookingId(), topic);
    }
}


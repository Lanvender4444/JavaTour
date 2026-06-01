package com.example.travelagent.mq;

import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
@RocketMQMessageListener(
        topic = "${travel-agent.mq.booking-topic}",
        consumerGroup = "${travel-agent.mq.booking-consumer-group}"
)
public class BookingEventConsumer implements RocketMQListener<BookingCreatedEvent> {

    private static final Logger log = LoggerFactory.getLogger(BookingEventConsumer.class);

    @Override
    public void onMessage(BookingCreatedEvent event) {
        log.info(
                "Consumed booking event. bookingId={}, userId={}, destination={}",
                event.getBookingId(),
                event.getUserId(),
                event.getDestinationCity()
        );
    }
}


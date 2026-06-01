package com.example.travelagent.service;

import com.example.travelagent.aop.LogExecution;
import com.example.travelagent.cache.HotDestinationCacheService;
import com.example.travelagent.dto.BookingRequest;
import com.example.travelagent.dto.BookingResponse;
import com.example.travelagent.entity.Booking;
import com.example.travelagent.entity.Destination;
import com.example.travelagent.entity.TravelPlan;
import com.example.travelagent.exception.BusinessException;
import com.example.travelagent.mapper.BookingMapper;
import com.example.travelagent.mapper.DestinationMapper;
import com.example.travelagent.mapper.TravelPlanMapper;
import com.example.travelagent.mq.BookingCreatedEvent;
import com.example.travelagent.mq.BookingEventProducer;
import com.example.travelagent.redis.RedisDistributedLock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingMapper bookingMapper;
    private final TravelPlanMapper travelPlanMapper;
    private final DestinationMapper destinationMapper;
    private final RedisDistributedLock redisDistributedLock;
    private final HotDestinationCacheService hotDestinationCacheService;
    private final BookingEventProducer bookingEventProducer;
    private final String bookingLockPrefix;

    public BookingService(
            BookingMapper bookingMapper,
            TravelPlanMapper travelPlanMapper,
            DestinationMapper destinationMapper,
            RedisDistributedLock redisDistributedLock,
            HotDestinationCacheService hotDestinationCacheService,
            BookingEventProducer bookingEventProducer,
            @Value("${travel-agent.redis.booking-lock-prefix}") String bookingLockPrefix
    ) {
        this.bookingMapper = bookingMapper;
        this.travelPlanMapper = travelPlanMapper;
        this.destinationMapper = destinationMapper;
        this.redisDistributedLock = redisDistributedLock;
        this.hotDestinationCacheService = hotDestinationCacheService;
        this.bookingEventProducer = bookingEventProducer;
        this.bookingLockPrefix = bookingLockPrefix;
    }

    @LogExecution
    @Transactional(rollbackFor = Exception.class)
    public BookingResponse createBooking(BookingRequest request) {
        String lockKey = bookingLockPrefix + ":" + request.userId() + ":" + request.planId();
        RedisDistributedLock.LockToken lockToken = redisDistributedLock
                .tryLock(lockKey, Duration.ofSeconds(15))
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "Booking is being processed, please retry later"));

        boolean unlockAfterTransaction = registerUnlockAfterTransaction(lockToken);
        try {
            if (bookingMapper.countByUserAndPlan(request.userId(), request.planId()) > 0) {
                throw new BusinessException(HttpStatus.CONFLICT, "This user has already booked the plan");
            }

            TravelPlan plan = travelPlanMapper.findById(request.planId());
            if (plan == null) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "Travel plan not found: " + request.planId());
            }

            Destination destination = destinationMapper.findById(plan.getDestinationId());
            if (destination == null) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "Destination not found for plan: " + request.planId());
            }

            Booking booking = new Booking();
            booking.setUserId(request.userId());
            booking.setPlanId(request.planId());
            booking.setContactName(request.contactName());
            booking.setContactPhone(request.contactPhone());
            booking.setStatus("CONFIRMED");

            try {
                bookingMapper.insert(booking);
            } catch (DuplicateKeyException ex) {
                throw new BusinessException(HttpStatus.CONFLICT, "This user has already booked the plan");
            }

            Booking saved = bookingMapper.findById(booking.getId());
            destinationMapper.increasePopularity(destination.getId(), 1);

            BookingCreatedEvent event = new BookingCreatedEvent(
                    saved.getId(),
                    saved.getUserId(),
                    saved.getPlanId(),
                    destination.getCityName(),
                    saved.getCreatedAt()
            );
            runAfterCommit(() -> {
                try {
                    hotDestinationCacheService.increaseHotScore(destination.getCityCode(), 1);
                } catch (Exception ex) {
                    log.warn("Failed to update hot destination cache after booking commit", ex);
                }
                bookingEventProducer.sendBookingCreated(event);
            });

            return new BookingResponse(
                    saved.getId(),
                    saved.getUserId(),
                    saved.getPlanId(),
                    destination.getCityName(),
                    saved.getStatus(),
                    saved.getCreatedAt()
            );
        } finally {
            if (!unlockAfterTransaction) {
                redisDistributedLock.unlock(lockToken);
            }
        }
    }

    private boolean registerUnlockAfterTransaction(RedisDistributedLock.LockToken lockToken) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return false;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                redisDistributedLock.unlock(lockToken);
            }
        });
        return true;
    }

    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}

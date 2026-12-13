package com.shreyansh.bookingservice.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Runs recovery on a timer. Switched off with booking.recovery.enabled=false (tests do this). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "booking.recovery.enabled", havingValue = "true", matchIfMissing = true)
public class BookingRecoveryScheduler {

    private final BookingRecoveryService recoveryService;

    public BookingRecoveryScheduler(BookingRecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @Scheduled(
            fixedDelayString = "${booking.recovery.interval:PT30S}",
            initialDelayString = "${booking.recovery.interval:PT30S}")
    public void run() {
        recoveryService.runOnce();
    }
}

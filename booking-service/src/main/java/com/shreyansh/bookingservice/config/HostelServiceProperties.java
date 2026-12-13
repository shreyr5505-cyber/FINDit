package com.shreyansh.bookingservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "hostel-service")
public record HostelServiceProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {
}

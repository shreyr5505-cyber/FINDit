package com.shreyansh.bookingservice.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
@EnableConfigurationProperties(HostelServiceProperties.class)
public class HostelClientConfig {

    @Bean
    public RestClient hostelRestClient(HostelServiceProperties properties) {
        return buildRestClient(properties.baseUrl(), properties.connectTimeout(), properties.readTimeout());
    }

    /**
     * Single place that wires the Hostel Service HTTP client, including timeouts. Also used by
     * the client tests so they exercise the real timeout configuration.
     */
    public static RestClient buildRestClient(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("hostel-service.base-url must be configured (HOSTEL_SERVICE_URL).");
        }
        requirePositive(connectTimeout, "hostel-service.connect-timeout");
        requirePositive(readTimeout, "hostel-service.read-timeout");

        String normalized = baseUrl.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }

        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connectTimeout)
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);

        return RestClient.builder()
                .baseUrl(normalized)
                .requestFactory(requestFactory)
                .build();
    }

    private static void requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalStateException(name + " must be a positive duration.");
        }
    }
}

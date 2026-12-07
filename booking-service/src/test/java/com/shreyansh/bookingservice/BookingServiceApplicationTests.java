package com.shreyansh.bookingservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class BookingServiceApplicationTests {

    @Test
    void contextLoadsWithH2() {
        // Fails if wiring, JPA mappings or the test profile are broken.
    }
}

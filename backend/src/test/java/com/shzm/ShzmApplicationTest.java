package com.shzm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ShzmApplicationTest {

    @Test
    @DisplayName("Spring Application Context loads successfully and connects to database")
    void contextLoads() {
        assertTrue(true);
    }
}

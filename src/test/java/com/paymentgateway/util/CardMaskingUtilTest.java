package com.paymentgateway.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CardMaskingUtilTest {

    private CardMaskingUtil cardMaskingUtil;

    @BeforeEach
    void setUp() {
        cardMaskingUtil = new CardMaskingUtil();
    }

    @Test
    void maskCardNumber_ValidCard() {
        String cardNumber = "4111111111111111";
        String masked = cardMaskingUtil.maskCardNumber(cardNumber);
        
        assertEquals("411111******1111", masked);
        assertTrue(masked.contains("******"));
    }

    @Test
    void maskCardNumber_ShortCard() {
        String cardNumber = "123456";
        String masked = cardMaskingUtil.maskCardNumber(cardNumber);
        
        assertEquals("****", masked);
    }

    @Test
    void maskCardNumber_Null() {
        String masked = cardMaskingUtil.maskCardNumber(null);
        assertEquals("****", masked);
    }

    @Test
    void isValidCardNumber_Valid() {
        // Valid Visa test card
        assertTrue(cardMaskingUtil.isValidCardNumber("4111111111111111"));
        
        // Valid Mastercard test card
        assertTrue(cardMaskingUtil.isValidCardNumber("5500000000000004"));
    }

    @Test
    void isValidCardNumber_Invalid() {
        assertFalse(cardMaskingUtil.isValidCardNumber("1234567890123456"));
        assertFalse(cardMaskingUtil.isValidCardNumber(null));
        assertFalse(cardMaskingUtil.isValidCardNumber(""));
        assertFalse(cardMaskingUtil.isValidCardNumber("123")); // Too short
    }

    @Test
    void hashSensitiveData() {
        String data = "sensitive-data";
        String hash1 = cardMaskingUtil.hashSensitiveData(data);
        String hash2 = cardMaskingUtil.hashSensitiveData(data);
        
        assertNotNull(hash1);
        assertEquals(hash1, hash2); // Same input should produce same hash
        assertNotEquals(data, hash1); // Hash should be different from original
    }
}

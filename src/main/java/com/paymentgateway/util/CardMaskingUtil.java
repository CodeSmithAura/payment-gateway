package com.paymentgateway.util;

import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

@Component
public class CardMaskingUtil {

    /**
     * Masks card number showing only first 6 and last 4 digits
     * Example: 1234567890123456 -> 123456******3456
     */
    public String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 10) {
            return "****";
        }
        
        int length = cardNumber.length();
        String first6 = cardNumber.substring(0, 6);
        String last4 = cardNumber.substring(length - 4);
        String masked = "*".repeat(length - 10);
        
        return first6 + masked + last4;
    }

    /**
     * Creates a one-way hash of sensitive data for storage
     */
    public String hashSensitiveData(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes());
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Validates card number using Luhn algorithm
     */
    public boolean isValidCardNumber(String cardNumber) {
        if ( !cardNumber.matches("^[0-9]{13,19}$")) {
            return false;
        }

        int sum = 0;
        boolean alternate = false;
        
        for (int i = cardNumber.length() - 1; i >= 0; i--) {
            int digit = Character.getNumericValue(cardNumber.charAt(i));
            
            if (alternate) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            
            sum += digit;
            alternate = !alternate;
        }
        
        return (sum % 10 == 0);
    }
}

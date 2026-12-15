
package com.coolieno1.auth.util;

import org.springframework.stereotype.Component;

@Component
public class PhoneNumberUtil {

    // Normalize Indian mobile numbers into +91XXXXXXXXXX format.
    public String normalizeIndianMobileNumber(String mobileNumber) {

        if (mobileNumber == null || mobileNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Mobile number is required"
            );
        }

        String normalized = mobileNumber.trim()
                .replaceAll("[\\s-]", "");

        if (normalized.matches("^[6-9]\\d{9}$")) {
            return "+91" + normalized;
        }

        if (normalized.matches("^\\+91[6-9]\\d{9}$")) {
            return normalized;
        }

        throw new IllegalArgumentException(
                "Enter a valid Indian mobile number"
        );
    }
}

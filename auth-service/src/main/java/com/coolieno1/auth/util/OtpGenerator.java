
package com.coolieno1.auth.util;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Locale;

@Component
public class OtpGenerator {

    private final SecureRandom secureRandom = new SecureRandom();

    // Generate a cryptographically secure six-digit OTP.
    public String generateOtp() {

        int otp = secureRandom.nextInt(1_000_000);

        // Keep leading zeros so the OTP always has six digits.
        return String.format(Locale.ROOT, "%06d", otp);
    }
}

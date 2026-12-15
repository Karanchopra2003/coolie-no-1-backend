
package com.coolieno1.auth.service;

import com.coolieno1.auth.enums.OtpChannel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
public class DevOtpNotificationSender implements OtpNotificationSender {

    private static final Logger log =
            LoggerFactory.getLogger(DevOtpNotificationSender.class);

    @Override
    public void sendOtp(OtpChannel channel, String destination, String otp) {

        log.info("========== DEVELOPMENT OTP ==========");
        log.info("Channel: {}", channel);
        log.info("Destination: {}", destination);
        log.info("OTP: {}", otp);
        log.info("=====================================");
    }
}

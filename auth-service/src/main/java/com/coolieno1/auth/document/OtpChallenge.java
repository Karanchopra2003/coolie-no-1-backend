
package com.coolieno1.auth.document;

import com.coolieno1.auth.enums.OtpChannel;
import com.coolieno1.auth.enums.OtpPurpose;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document(collection = "otp_challenges")
public class OtpChallenge {

    @Id
    private String id;

    private String pendingRegistrationId;

    private String userId;

    private OtpPurpose purpose;

    private OtpChannel channel;

    private String destination;

    private String otpHash;

    private Instant expiresAt;

    private int attemptCount;

    private int maxAttempts;

    private Instant resendAvailableAt;

    private Instant consumedAt;

    private Instant createdAt;
}


package com.coolieno1.auth.document;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document(collection = "pending_registrations")
public class PendingRegistration {

    @Id
    private String id;

    private String fullName;

    private String mobileNumber;

    private String email;

    private String passwordHash;

    private String otpChallengeId;

    private Instant termsAcceptedAt;

    private Instant privacyPolicyAcceptedAt;

    private Instant expiresAt;

    private Instant createdAt;
}

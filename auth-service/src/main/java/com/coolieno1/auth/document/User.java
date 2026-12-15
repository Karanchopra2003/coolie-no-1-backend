
package com.coolieno1.auth.document;

import com.coolieno1.auth.enums.UserRole;
import com.coolieno1.auth.enums.UserStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document(collection = "users")
public class User {

    @Id
    private String id;

    private String fullName;

    private String mobileNumber;

    private String email;

    private String passwordHash;

    private UserRole role;

    private UserStatus status;

    private boolean mobileVerified;

    private boolean emailVerified;

    private Instant termsAcceptedAt;

    private Instant privacyPolicyAcceptedAt;

    private Instant createdAt;

    private Instant updatedAt;
}

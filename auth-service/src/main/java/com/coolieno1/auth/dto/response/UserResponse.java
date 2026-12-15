
package com.coolieno1.auth.dto.response;

import com.coolieno1.auth.enums.UserRole;
import com.coolieno1.auth.enums.UserStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class UserResponse {

    private String id;

    private String fullName;

    private String mobileNumber;

    private String email;

    private UserRole role;

    private UserStatus status;

    private boolean mobileVerified;

    private boolean emailVerified;

    private Instant createdAt;
}

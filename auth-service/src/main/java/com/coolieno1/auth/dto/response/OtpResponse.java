
package com.coolieno1.auth.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OtpResponse {

    private String challengeId;

    private String message;

    private long expiresIn;

    private long resendAvailableIn;
}

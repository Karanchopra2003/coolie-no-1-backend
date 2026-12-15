
package com.coolieno1.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SendOtpRequest {

    @NotBlank(message = "Mobile number is required")
    @Pattern(
            regexp = "^(?:[6-9]\\d{9}|\\+91[6-9]\\d{9})$",
            message = "Enter a valid Indian mobile number"
    )
    private String mobileNumber;
}

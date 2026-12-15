
package com.coolieno1.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PasswordLoginRequest {

    @NotBlank(message = "Mobile number or email is required")
    @Size(max = 254, message = "Identifier cannot exceed 254 characters")
    private String identifier;

    @NotBlank(message = "Password is required")
    @Size(max = 72, message = "Password cannot exceed 72 characters")
    private String password;
}

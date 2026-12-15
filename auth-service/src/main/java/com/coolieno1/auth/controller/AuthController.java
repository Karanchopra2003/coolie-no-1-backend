
package com.coolieno1.auth.controller;

import com.coolieno1.auth.document.User;

import com.coolieno1.auth.dto.request.RegisterRequest;
import com.coolieno1.auth.dto.request.VerifyRegistrationOtpRequest;
import com.coolieno1.auth.dto.request.SendOtpRequest;
import com.coolieno1.auth.dto.request.VerifyOtpRequest;
import com.coolieno1.auth.dto.request.PasswordLoginRequest;
import com.coolieno1.auth.dto.request.ForgotPasswordRequest;
import com.coolieno1.auth.dto.request.ResetPasswordRequest;
import com.coolieno1.auth.dto.request.RefreshTokenRequest;
import com.coolieno1.auth.dto.request.ResendOtpRequest;

import com.coolieno1.auth.dto.response.AuthResponse;
import com.coolieno1.auth.dto.response.OtpResponse;
import com.coolieno1.auth.dto.response.MessageResponse;
import com.coolieno1.auth.dto.response.UserResponse;

import com.coolieno1.auth.service.AuthService;
import com.coolieno1.auth.service.RegistrationService;
import com.coolieno1.auth.service.PasswordService;
import com.coolieno1.auth.service.OtpService;

import com.coolieno1.auth.enums.OtpPurpose;


import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RegistrationService registrationService;
    private final PasswordService passwordService;
    private final OtpService otpService;

    public AuthController(
            AuthService authService,
            RegistrationService registrationService,
            PasswordService passwordService,
            OtpService otpService
    ) {
        this.authService = authService;
        this.registrationService = registrationService;
        this.passwordService = passwordService;
        this.otpService = otpService;
    }

    // 1. Passenger registration.
    @PostMapping("/register")
    public ResponseEntity<OtpResponse> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(registrationService.register(request));
    }

    // 2. Verify registration OTP.
    @PostMapping("/register/verify-otp")
    public ResponseEntity<AuthResponse> verifyRegistrationOtp(
            @Valid @RequestBody VerifyRegistrationOtpRequest request
    ) {
        User user = registrationService.verifyRegistrationOtp(request);

        return ResponseEntity.ok(
                authService.issueTokensForUser(user)
        );
    }

    // 3. Resend registration OTP.
    @PostMapping("/register/resend-otp")
    public ResponseEntity<OtpResponse> resendRegistrationOtp(
            @Valid @RequestBody ResendOtpRequest request
    ) {
        return ResponseEntity.ok(
                registrationService.resendRegistrationOtp(
                        request.getChallengeId()
                )
        );
    }

    // 4. Send OTP for login.
    @PostMapping("/login/otp/send")
    public ResponseEntity<OtpResponse> sendLoginOtp(
            @Valid @RequestBody SendOtpRequest request
    ) {
        return ResponseEntity.ok(authService.sendLoginOtp(request));
    }

    // 5. Verify login OTP.
    @PostMapping("/login/otp/verify")
    public ResponseEntity<AuthResponse> verifyLoginOtp(
            @Valid @RequestBody VerifyOtpRequest request
    ) {
        return ResponseEntity.ok(authService.verifyLoginOtp(request));
    }

    // 6. Password login.
    @PostMapping("/login/password")
    public ResponseEntity<AuthResponse> loginWithPassword(
            @Valid @RequestBody PasswordLoginRequest request
    ) {
        return ResponseEntity.ok(
                authService.loginWithPassword(request)
        );
    }

    // 7. Forgot password.
    @PostMapping("/password/forgot")
    public ResponseEntity<OtpResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        return ResponseEntity.ok(
                passwordService.forgotPassword(request)
        );
    }

    // 8. Reset password.
    @PostMapping("/password/reset")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        return ResponseEntity.ok(
                passwordService.resetPassword(request)
        );
    }

    // 9. Refresh access token.
    @PostMapping("/token/refresh")
    public ResponseEntity<AuthResponse> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request
    ) {
        return ResponseEntity.ok(
                authService.refreshToken(request)
        );
    }

    // 10. Logout.
    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(
            @Valid @RequestBody RefreshTokenRequest request
    ) {
        return ResponseEntity.ok(authService.logout(request));
    }

    // 11. Current authenticated user.
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                authService.getCurrentUser(authentication.getName())
        );
    }

}

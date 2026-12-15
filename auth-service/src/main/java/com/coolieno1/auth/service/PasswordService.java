
package com.coolieno1.auth.service;

import com.coolieno1.auth.document.OtpChallenge;
import com.coolieno1.auth.document.User;

import com.coolieno1.auth.dto.request.PasswordLoginRequest;
import com.coolieno1.auth.dto.request.ForgotPasswordRequest;
import com.coolieno1.auth.dto.request.ResetPasswordRequest;
import com.coolieno1.auth.exception.InvalidCredentialsException;
import com.coolieno1.auth.repository.OtpChallengeRepository;


import com.coolieno1.auth.dto.response.OtpResponse;
import com.coolieno1.auth.dto.response.MessageResponse;
import java.util.UUID;
import com.coolieno1.auth.enums.OtpChannel;
import com.coolieno1.auth.enums.OtpPurpose;
import com.coolieno1.auth.enums.UserStatus;

import com.coolieno1.auth.exception.AccountBlockedException;
import com.coolieno1.auth.exception.InvalidOtpException;
import com.coolieno1.auth.exception.ResourceNotFoundException;

import com.coolieno1.auth.repository.UserRepository;
import com.coolieno1.auth.repository.RefreshTokenRepository;

import com.coolieno1.auth.util.PhoneNumberUtil;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;

@Service
public class PasswordService {

    private final UserRepository userRepository;
    private final OtpChallengeRepository otpChallengeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OtpService otpService;
    private final PasswordEncoder passwordEncoder;
    private final PhoneNumberUtil phoneNumberUtil;
    private final TokenService tokenService;

    public PasswordService(
            UserRepository userRepository,
            OtpChallengeRepository otpChallengeRepository,
            RefreshTokenRepository refreshTokenRepository,
            OtpService otpService,
            PasswordEncoder passwordEncoder,
            PhoneNumberUtil phoneNumberUtil,
            TokenService tokenService

    ) {
        this.userRepository = userRepository;
        this.otpChallengeRepository = otpChallengeRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.otpService = otpService;
        this.passwordEncoder = passwordEncoder;
        this.phoneNumberUtil = phoneNumberUtil;
        this.tokenService = tokenService;

    }

    // 1. Password login.
    public User loginWithPassword(PasswordLoginRequest request) {

        String identifier = request.getIdentifier().trim();
        User user;

        if (identifier.contains("@")) {
            user = userRepository.findByEmail(
                    identifier.toLowerCase(Locale.ROOT)
            ).orElseThrow(() ->
                    new InvalidCredentialsException(
                            "Invalid mobile/email or password"
                    )
            );
        } else {
            String mobileNumber =
                    phoneNumberUtil.normalizeIndianMobileNumber(identifier);

            user = userRepository.findByMobileNumber(mobileNumber)
                    .orElseThrow(() ->
                            new InvalidCredentialsException(
                                    "Invalid mobile/email or password"
                            )
                    );
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccountBlockedException(
                    "Your account is currently unavailable"
            );
        }

        if (!user.isMobileVerified()) {
            throw new AccountBlockedException(
                    "Please verify your mobile number first"
            );
        }

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash()
        )) {
            throw new InvalidCredentialsException(
                    "Invalid mobile/email or password"
            );
        }

        return user;
    }

    // 2. Forgot password.
    public OtpResponse forgotPassword(ForgotPasswordRequest request) {

        String identifier = request.getIdentifier().trim();

        User user;

        if (identifier.contains("@")) {

            user = userRepository.findByEmail(
                    identifier.toLowerCase(Locale.ROOT)
            ).orElse(null);

            // Email reset is allowed only for verified email addresses.
            if (user == null || !user.isEmailVerified()) {
                return genericForgotPasswordResponse();
            }

            OtpChallenge challenge = otpService.createChallenge(
                    OtpPurpose.PASSWORD_RESET,
                    OtpChannel.EMAIL,
                    user.getEmail(),
                    null,
                    user.getId()
            );

            return genericForgotPasswordResponse(challenge.getId());
        }

        String mobileNumber =
                phoneNumberUtil.normalizeIndianMobileNumber(identifier);

        user = userRepository.findByMobileNumber(mobileNumber)
                .orElse(null);

        if (user != null && user.isMobileVerified()) {

            OtpChallenge challenge = otpService.createChallenge(
                    OtpPurpose.PASSWORD_RESET,
                    OtpChannel.SMS,
                    user.getMobileNumber(),
                    null,
                    user.getId()
            );

            return genericForgotPasswordResponse(challenge.getId());
        }

        return genericForgotPasswordResponse();
    }

    // Same response structure and message for every identifier.
    private OtpResponse genericForgotPasswordResponse() {

        // This ID does not belong to any actual OTP challenge.
        return genericForgotPasswordResponse(
                UUID.randomUUID().toString()
        );
    }

    // Response for both eligible and ineligible accounts.
    private OtpResponse genericForgotPasswordResponse(String challengeId) {

        return new OtpResponse(
                challengeId,
                "If the account is eligible, a reset OTP has been sent.",
                300,
                30
        );
    }

    // 3. Reset password.
    public MessageResponse resetPassword(
            ResetPasswordRequest request
    ) {

        // First, find the challenge without consuming it.
        OtpChallenge challenge = otpChallengeRepository
                .findById(request.getChallengeId())
                .orElseThrow(() ->
                        new InvalidOtpException(
                                "Invalid password reset challenge"
                        )
                );

        // Verify that this challenge belongs to password reset.
        if (challenge.getPurpose() != OtpPurpose.PASSWORD_RESET) {
            throw new InvalidOtpException(
                    "Invalid password reset challenge"
            );
        }

        if (challenge.getUserId() == null) {
            throw new InvalidOtpException(
                    "Invalid password reset challenge"
            );
        }

        // Find the account associated with this challenge.
        User user = userRepository.findById(challenge.getUserId())
                .orElseThrow(() ->
                        new InvalidOtpException(
                                "Invalid password reset challenge"
                        )
                );

        // Verify that the OTP destination belongs to this account.
        boolean validDestination;

        if (challenge.getChannel() == OtpChannel.SMS) {
            validDestination = user.isMobileVerified()
                    && user.getMobileNumber().equals(
                    challenge.getDestination()
            );
        } else {
            validDestination = user.isEmailVerified()
                    && user.getEmail() != null
                    && user.getEmail().equalsIgnoreCase(
                    challenge.getDestination()
            );
        }

        if (!validDestination) {
            throw new InvalidOtpException(
                    "Password reset challenge is not valid for this account"
            );
        }

        // Only now verify and atomically consume the OTP.
        otpService.verifyAndConsume(
                request.getChallengeId(),
                OtpPurpose.PASSWORD_RESET,
                request.getOtp()
        );

        // Update password.
        user.setPasswordHash(
                passwordEncoder.encode(request.getNewPassword())
        );

        user.setUpdatedAt(Instant.now());

        userRepository.save(user);

        // Revoke all existing sessions.
        tokenService.revokeAllUserTokens(user.getId());

        return new MessageResponse(
                "Password has been reset successfully"
        );
    }

}


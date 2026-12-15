
package com.coolieno1.auth.service;

import com.coolieno1.auth.document.OtpChallenge;
import com.coolieno1.auth.document.User;
import com.coolieno1.auth.document.RefreshToken;
import com.coolieno1.auth.config.JwtConfig;

import com.coolieno1.auth.dto.request.SendOtpRequest;
import com.coolieno1.auth.dto.request.VerifyOtpRequest;
import com.coolieno1.auth.dto.request.PasswordLoginRequest;
import com.coolieno1.auth.dto.request.RefreshTokenRequest;

import com.coolieno1.auth.dto.response.AuthResponse;
import com.coolieno1.auth.dto.response.OtpResponse;
import com.coolieno1.auth.dto.response.MessageResponse;
import com.coolieno1.auth.dto.response.UserResponse;

import com.coolieno1.auth.enums.OtpChannel;
import com.coolieno1.auth.enums.OtpPurpose;
import com.coolieno1.auth.enums.UserStatus;

import com.coolieno1.auth.exception.AccountBlockedException;
import com.coolieno1.auth.exception.InvalidOtpException;
import com.coolieno1.auth.exception.ResourceNotFoundException;

import com.coolieno1.auth.repository.UserRepository;
import com.coolieno1.auth.repository.OtpChallengeRepository;

import com.coolieno1.auth.util.PhoneNumberUtil;

import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OtpChallengeRepository otpChallengeRepository;

    private final OtpService otpService;
    private final PasswordService passwordService;

    private final JwtService jwtService;
    private final TokenService tokenService;

    private final PhoneNumberUtil phoneNumberUtil;

    private final JwtConfig jwtConfig;

    public AuthService(
            UserRepository userRepository,
            OtpChallengeRepository otpChallengeRepository,
            OtpService otpService,
            PasswordService passwordService,
            JwtService jwtService,
            TokenService tokenService,
            PhoneNumberUtil phoneNumberUtil,
            JwtConfig jwtConfig

    ) {
        this.userRepository = userRepository;
        this.otpChallengeRepository = otpChallengeRepository;
        this.otpService = otpService;
        this.passwordService = passwordService;
        this.jwtService = jwtService;
        this.tokenService = tokenService;
        this.phoneNumberUtil = phoneNumberUtil;
        this.jwtConfig = jwtConfig;
    }

    // 1. Send OTP for login.
    public OtpResponse sendLoginOtp(SendOtpRequest request) {

        String mobileNumber =
                phoneNumberUtil.normalizeIndianMobileNumber(
                        request.getMobileNumber()
                );

        User user = userRepository.findByMobileNumber(mobileNumber)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Unable to process login request"
                        )
                );

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccountBlockedException(
                    "Your account is currently unavailable"
            );
        }

        if (!user.isMobileVerified()) {
            throw new AccountBlockedException(
                    "Mobile number is not verified"
            );
        }

        OtpChallenge challenge = otpService.createChallenge(
                OtpPurpose.LOGIN,
                OtpChannel.SMS,
                user.getMobileNumber(),
                null,
                user.getId()
        );

        return createOtpResponse(challenge);
    }

    // 2. Verify OTP login.
    public AuthResponse verifyLoginOtp(VerifyOtpRequest request) {

        OtpChallenge challenge = otpService.verifyAndConsume(
                request.getChallengeId(),
                OtpPurpose.LOGIN,
                request.getOtp()
        );

        if (challenge.getUserId() == null) {
            throw new InvalidOtpException(
                    "Invalid login challenge"
            );
        }

        User user = userRepository.findById(challenge.getUserId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        )
                );

// Check whether the account is active.
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccountBlockedException(
                    "Your account is currently unavailable"
            );
        }

        if (!user.isMobileVerified()) {
            throw new AccountBlockedException(
                    "Mobile number is not verified"
            );
        }

        if (!user.getMobileNumber().equals(challenge.getDestination())) {
            throw new InvalidOtpException(
                    "Login challenge does not match the account"
            );
        }

        return createAuthResponse(user);
    }

    // 3. Password login.
    public AuthResponse loginWithPassword(
            PasswordLoginRequest request
    ) {
        User user = passwordService.loginWithPassword(request);
        return createAuthResponse(user);
    }

    // 4. Refresh access token.

    public AuthResponse refreshToken(RefreshTokenRequest request) {

        RefreshToken refreshToken = tokenService.validateRefreshToken(
                request.getRefreshToken()
        );

        User user = userRepository.findById(refreshToken.getUserId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        if (user.getStatus() != UserStatus.ACTIVE) {
            tokenService.revokeAllUserTokens(user.getId());

            throw new AccountBlockedException(
                    "Your account is currently unavailable"
            );
        }

        String newRefreshToken = tokenService.rotateRefreshToken(
                request.getRefreshToken()
        );

        return createAuthResponse(user, newRefreshToken);
    }

    // 5. Logout.
    public MessageResponse logout(RefreshTokenRequest request) {

        tokenService.revokeRefreshToken(request.getRefreshToken());

        return new MessageResponse("Logged out successfully");
    }

    // 6. Current authenticated user.
    public UserResponse getCurrentUser(String userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        )
                );

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccountBlockedException(
                    "Your account is currently unavailable"
            );
        }

        return mapUserResponse(user);
    }

    // Generate access and refresh tokens.

    private AuthResponse createAuthResponse(User user) {

        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = tokenService.createRefreshToken(user.getId());

        return buildAuthResponse(user, accessToken, refreshToken);
    }

    private AuthResponse createAuthResponse(
            User user,
            String refreshToken
    ) {

        String accessToken = jwtService.generateAccessToken(user);

        return buildAuthResponse(user, accessToken, refreshToken);
    }

    private AuthResponse buildAuthResponse(
            User user,
            String accessToken,
            String refreshToken
    ) {

        AuthResponse response = new AuthResponse();

        response.setAccessToken(accessToken);
        response.setRefreshToken(refreshToken);
        response.setTokenType("Bearer");
        response.setAccessTokenExpiresIn(
                jwtConfig.getAccessTokenExpirationMs() / 1000
        );
        response.setUser(mapUserResponse(user));

        return response;
    }

    private OtpResponse createOtpResponse(OtpChallenge challenge) {

        OtpResponse response = new OtpResponse();

        response.setChallengeId(challenge.getId());
        response.setMessage("Login OTP sent successfully");
        response.setExpiresIn(300);
        response.setResendAvailableIn(30);

        return response;
    }

    private UserResponse mapUserResponse(User user) {

        UserResponse response = new UserResponse();

        response.setId(user.getId());
        response.setFullName(user.getFullName());
        response.setMobileNumber(user.getMobileNumber());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole());
        response.setStatus(user.getStatus());
        response.setMobileVerified(user.isMobileVerified());
        response.setEmailVerified(user.isEmailVerified());
        response.setCreatedAt(user.getCreatedAt());

        return response;
    }

    public AuthResponse issueTokensForUser(User user) {
        return createAuthResponse(user);
    }
}

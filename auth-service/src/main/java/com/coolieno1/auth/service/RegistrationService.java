
package com.coolieno1.auth.service;

import com.coolieno1.auth.document.PendingRegistration;
import com.coolieno1.auth.document.OtpChallenge;
import com.coolieno1.auth.document.User;

import com.coolieno1.auth.dto.request.RegisterRequest;
import com.coolieno1.auth.dto.request.VerifyRegistrationOtpRequest;
import com.coolieno1.auth.dto.response.OtpResponse;

import com.coolieno1.auth.enums.OtpChannel;
import com.coolieno1.auth.enums.OtpPurpose;
import com.coolieno1.auth.enums.UserRole;
import com.coolieno1.auth.enums.UserStatus;

import com.coolieno1.auth.exception.DuplicateResourceException;
import com.coolieno1.auth.exception.InvalidOtpException;
import com.coolieno1.auth.exception.ResourceNotFoundException;

import com.coolieno1.auth.repository.PendingRegistrationRepository;
import com.coolieno1.auth.repository.UserRepository;

import com.coolieno1.auth.util.PhoneNumberUtil;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final PendingRegistrationRepository pendingRegistrationRepository;
    private final OtpService otpService;
    private final PasswordEncoder passwordEncoder;
    private final PhoneNumberUtil phoneNumberUtil;

    public RegistrationService(
            UserRepository userRepository,
            PendingRegistrationRepository pendingRegistrationRepository,
            OtpService otpService,
            PasswordEncoder passwordEncoder,
            PhoneNumberUtil phoneNumberUtil
    ) {
        this.userRepository = userRepository;
        this.pendingRegistrationRepository = pendingRegistrationRepository;
        this.otpService = otpService;
        this.passwordEncoder = passwordEncoder;
        this.phoneNumberUtil = phoneNumberUtil;
    }

    // Step 1: Start passenger registration.
    public OtpResponse register(RegisterRequest request) {

        String mobileNumber =
                phoneNumberUtil.normalizeIndianMobileNumber(
                        request.getMobileNumber()
                );

        String email = normalizeEmail(request.getEmail());

        if (userRepository.existsByMobileNumber(mobileNumber)) {
            throw new DuplicateResourceException(
                    "An account already exists with this mobile number"
            );
        }

        if (email != null && userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException(
                    "An account already exists with this email"
            );
        }

        // Check whether an earlier pending registration exists.
        pendingRegistrationRepository
                .findByMobileNumber(mobileNumber)
                .ifPresent(existing -> {

                    if (existing.getExpiresAt().isAfter(Instant.now())) {
                        throw new DuplicateResourceException(
                                "A registration is already pending for this mobile number"
                        );
                    }

                    // TTL deletion is asynchronous, so remove expired
                    // pending registrations explicitly.
                    pendingRegistrationRepository.delete(existing);
                });

        Instant now = Instant.now();

        PendingRegistration pending = new PendingRegistration();

        pending.setFullName(request.getFullName().trim());
        pending.setMobileNumber(mobileNumber);
        pending.setEmail(email);
        pending.setPasswordHash(
                passwordEncoder.encode(request.getPassword())
        );

        pending.setTermsAcceptedAt(now);
        pending.setPrivacyPolicyAcceptedAt(now);

        pending.setCreatedAt(now);
        pending.setExpiresAt(now.plus(15, ChronoUnit.MINUTES));

        PendingRegistration savedPending =
                pendingRegistrationRepository.save(pending);

        try {
            OtpChallenge challenge = otpService.createChallenge(
                    OtpPurpose.REGISTRATION,
                    OtpChannel.SMS,
                    mobileNumber,
                    savedPending.getId(),
                    null
            );

            savedPending.setOtpChallengeId(challenge.getId());
            pendingRegistrationRepository.save(savedPending);

            OtpResponse response = new OtpResponse();
            response.setChallengeId(challenge.getId());
            response.setMessage("Registration OTP sent successfully");
            response.setExpiresIn(300);
            response.setResendAvailableIn(30);

            return response;

        } catch (RuntimeException exception) {

            pendingRegistrationRepository.delete(savedPending);
            throw exception;
        }
    }

    // Step 2: Verify registration OTP and create passenger account.
    @Transactional
    public User verifyRegistrationOtp(
            VerifyRegistrationOtpRequest request
    ) {

        OtpChallenge challenge = otpService.verifyAndConsume(
                request.getChallengeId(),
                OtpPurpose.REGISTRATION,
                request.getOtp()
        );

        if (challenge.getPendingRegistrationId() == null) {
            throw new InvalidOtpException(
                    "Invalid registration challenge"
            );
        }

        PendingRegistration pending =
                pendingRegistrationRepository
                        .findById(challenge.getPendingRegistrationId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Pending registration not found"
                                )
                        );

        if (!pending.getExpiresAt().isAfter(Instant.now())) {
            throw new InvalidOtpException(
                    "Pending registration has expired"
            );
        }

        if (!challenge.getId().equals(pending.getOtpChallengeId())) {
            throw new InvalidOtpException(
                    "Registration challenge does not match"
            );
        }

        // Check again before creating the account.
        if (userRepository.existsByMobileNumber(pending.getMobileNumber())) {
            throw new DuplicateResourceException(
                    "An account already exists with this mobile number"
            );
        }
        if (pending.getEmail() != null &&
                userRepository.existsByEmail(pending.getEmail())) {

            throw new DuplicateResourceException(
                    "An account already exists with this email"
            );
        }

        User user = new User();

        user.setFullName(pending.getFullName());
        user.setMobileNumber(pending.getMobileNumber());
        user.setEmail(pending.getEmail());
        user.setPasswordHash(pending.getPasswordHash());

        // Passenger role is assigned by the backend.
        // The client cannot choose its own role.
        user.setRole(UserRole.PASSENGER);
        user.setStatus(UserStatus.ACTIVE);

        user.setMobileVerified(true);
        user.setEmailVerified(false);

        user.setTermsAcceptedAt(pending.getTermsAcceptedAt());
        user.setPrivacyPolicyAcceptedAt(
                pending.getPrivacyPolicyAcceptedAt()
        );

        Instant now = Instant.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        User savedUser = userRepository.save(user);

        pendingRegistrationRepository.delete(pending);

        return savedUser;
    }

    // Resend registration OTP and update the pending registration.
    public OtpResponse resendRegistrationOtp(String oldChallengeId) {

        OtpChallenge newChallenge = otpService.resendChallenge(
                oldChallengeId,
                OtpPurpose.REGISTRATION
        );

        if (newChallenge.getPendingRegistrationId() == null) {
            throw new InvalidOtpException(
                    "Invalid registration challenge"
            );
        }

        PendingRegistration pending = pendingRegistrationRepository
                .findById(newChallenge.getPendingRegistrationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Pending registration not found"
                        )
                );

        if (!pending.getExpiresAt().isAfter(Instant.now())) {
            throw new InvalidOtpException(
                    "Pending registration has expired"
            );
        }

        // IMPORTANT: Store the new challenge ID.
        pending.setOtpChallengeId(newChallenge.getId());

        pendingRegistrationRepository.save(pending);

        OtpResponse response = new OtpResponse();
        response.setChallengeId(newChallenge.getId());
        response.setMessage("Registration OTP resent successfully");
        response.setExpiresIn(300);
        response.setResendAvailableIn(30);

        return response;
    }

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }
}

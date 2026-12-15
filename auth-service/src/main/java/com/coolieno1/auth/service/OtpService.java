
package com.coolieno1.auth.service;

import com.coolieno1.auth.document.OtpChallenge;
import com.coolieno1.auth.enums.OtpChannel;
import com.coolieno1.auth.enums.OtpPurpose;
import com.coolieno1.auth.repository.OtpChallengeRepository;
import com.coolieno1.auth.util.OtpGenerator;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import com.coolieno1.auth.exception.InvalidOtpException;
import com.coolieno1.auth.exception.OtpExpiredException;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class OtpService {

    private static final long OTP_EXPIRATION_MINUTES = 5;
    private static final long RESEND_COOLDOWN_SECONDS = 30;
    private static final int MAX_ATTEMPTS = 5;

    private final OtpChallengeRepository otpChallengeRepository;
    private final OtpGenerator otpGenerator;
    private final OtpNotificationSender notificationSender;
    private final PasswordEncoder passwordEncoder;
    private final MongoTemplate mongoTemplate;

    public OtpService(
            OtpChallengeRepository otpChallengeRepository,
            OtpGenerator otpGenerator,
            OtpNotificationSender notificationSender,
            PasswordEncoder passwordEncoder,
            MongoTemplate mongoTemplate
    ) {
        this.otpChallengeRepository = otpChallengeRepository;
        this.otpGenerator = otpGenerator;
        this.notificationSender = notificationSender;
        this.passwordEncoder = passwordEncoder;
        this.mongoTemplate = mongoTemplate;
    }

    // Create and send a new OTP challenge.
    public OtpChallenge createChallenge(
            OtpPurpose purpose,
            OtpChannel channel,
            String destination,
            String pendingRegistrationId,
            String userId
    ) {

        String otp = otpGenerator.generateOtp();

        Instant now = Instant.now();

        OtpChallenge challenge = new OtpChallenge();

        // Use UUIDs so real and placeholder challenge IDs have the same format.
        challenge.setId(UUID.randomUUID().toString());

        challenge.setPendingRegistrationId(pendingRegistrationId);
        challenge.setUserId(userId);
        challenge.setPurpose(purpose);
        challenge.setChannel(channel);
        challenge.setDestination(destination);

        // Never store the original OTP.
        challenge.setOtpHash(passwordEncoder.encode(otp));

        challenge.setCreatedAt(now);
        challenge.setExpiresAt(
                now.plusSeconds(OTP_EXPIRATION_MINUTES * 60)
        );

        challenge.setResendAvailableAt(
                now.plusSeconds(RESEND_COOLDOWN_SECONDS)
        );

        challenge.setAttemptCount(0);
        challenge.setMaxAttempts(MAX_ATTEMPTS);

        OtpChallenge savedChallenge =
                otpChallengeRepository.save(challenge);

        try {
            // Deliver OTP through the configured SMS/email provider.
            notificationSender.sendOtp(channel, destination, otp);

        } catch (RuntimeException exception) {

            // Do not leave a usable challenge if delivery fails.
            Query query = Query.query(
                    Criteria.where("_id").is(savedChallenge.getId())
            );

            mongoTemplate.updateFirst(
                    query,
                    new Update().set("consumedAt", Instant.now()),
                    OtpChallenge.class
            );

            throw new IllegalStateException(
                    "Unable to deliver OTP",
                    exception
            );
        }

        return savedChallenge;
    }

    // Verify an OTP and consume its challenge atomically.
    public OtpChallenge verifyAndConsume(
            String challengeId,
            OtpPurpose expectedPurpose,
            String submittedOtp
    ) {

        Instant now = Instant.now();

        OtpChallenge challenge = otpChallengeRepository
                .findById(challengeId)
                .orElseThrow(() ->
                        new InvalidOtpException(
                                "Invalid OTP challenge"
                        )
                );

        if (challenge.getPurpose() != expectedPurpose) {
            throw new InvalidOtpException(
                    "OTP purpose does not match"
            );
        }

        if (challenge.getConsumedAt() != null) {
            throw new InvalidOtpException(
                    "OTP has already been used"
            );
        }

        if (!challenge.getExpiresAt().isAfter(now)) {
            throw new OtpExpiredException(
                    "OTP has expired"
            );
        }

        if (challenge.getAttemptCount() >= challenge.getMaxAttempts()) {
            throw new InvalidOtpException(
                    "Maximum OTP attempts exceeded"
            );
        }

        // Check the submitted OTP against the stored BCrypt hash.
        boolean otpMatches = passwordEncoder.matches(
                submittedOtp,
                challenge.getOtpHash()
        );

        Query activeChallengeQuery = Query.query(
                Criteria.where("_id").is(challengeId)
                        .and("purpose").is(expectedPurpose)
                        .and("consumedAt").is(null)
                        .and("expiresAt").gt(now)
                        .and("attemptCount").lt(challenge.getMaxAttempts())
                        .and("otpHash").is(challenge.getOtpHash())
        );

        if (!otpMatches) {

            // Increment attempts atomically.
            var result = mongoTemplate.updateFirst(
                    activeChallengeQuery,
                    new Update().inc("attemptCount", 1),
                    OtpChallenge.class
            );

            if (result.getModifiedCount() == 0) {
                throw new InvalidOtpException(
                        "OTP is no longer valid"
                );
            }

            throw new InvalidOtpException(
                    "Incorrect OTP"
            );
        }

        // Only one concurrent request can consume this challenge.
        OtpChallenge consumedChallenge = mongoTemplate.findAndModify(
                activeChallengeQuery,
                new Update().set("consumedAt", now),
                FindAndModifyOptions.options().returnNew(true),
                OtpChallenge.class
        );

        if (consumedChallenge == null) {
            throw new InvalidOtpException(
                    "OTP is no longer valid or has already been used"
            );
        }

        return consumedChallenge;
    }


    // Resend an OTP using an existing challenge.
    public OtpChallenge resendChallenge(
            String challengeId,
            OtpPurpose expectedPurpose
    ) {

        Instant now = Instant.now();

        // Find the existing challenge.
        OtpChallenge oldChallenge = otpChallengeRepository
                .findById(challengeId)
                .orElseThrow(() ->
                        new InvalidOtpException(
                                "OTP challenge not found"
                        )
                );

        if (oldChallenge.getPurpose() != expectedPurpose) {
            throw new InvalidOtpException(
                    "OTP purpose does not match"
            );
        }

        if (oldChallenge.getConsumedAt() != null) {
            throw new InvalidOtpException(
                    "OTP challenge has already been used"
            );
        }

        if (!oldChallenge.getExpiresAt().isAfter(now)) {
            throw new OtpExpiredException(
                    "OTP challenge has expired"
            );
        }

        if (oldChallenge.getAttemptCount() >= oldChallenge.getMaxAttempts()) {
            throw new InvalidOtpException(
                    "Maximum OTP attempts exceeded"
            );
        }

        if (oldChallenge.getResendAvailableAt().isAfter(now)) {
            throw new InvalidOtpException(
                    "Please wait before requesting another OTP"
            );
        }

        // Atomically consume the old challenge.
        // Only one concurrent resend request can succeed.
        Query query = Query.query(
                Criteria.where("_id").is(challengeId)
                        .and("purpose").is(expectedPurpose)
                        .and("consumedAt").is(null)
                        .and("expiresAt").gt(now)
                        .and("resendAvailableAt").lte(now)
                        .and("attemptCount").lt(oldChallenge.getMaxAttempts())
        );

        OtpChallenge consumedChallenge = mongoTemplate.findAndModify(
                query,
                new Update().set("consumedAt", now),
                FindAndModifyOptions.options().returnNew(true),
                OtpChallenge.class
        );

        if (consumedChallenge == null) {
            throw new InvalidOtpException(
                    "OTP cannot be resent. Please try again."
            );
        }

        // Generate and deliver a completely new OTP.
        return createChallenge(
                consumedChallenge.getPurpose(),
                consumedChallenge.getChannel(),
                consumedChallenge.getDestination(),
                consumedChallenge.getPendingRegistrationId(),
                consumedChallenge.getUserId()
        );
    }

}

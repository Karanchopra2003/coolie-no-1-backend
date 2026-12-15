package com.coolieno1.auth.repository;

import com.coolieno1.auth.document.OtpChallenge;
import com.coolieno1.auth.enums.OtpPurpose;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface OtpChallengeRepository
        extends MongoRepository<OtpChallenge, String> {

    Optional<OtpChallenge> findByPendingRegistrationIdAndPurposeAndConsumedAtIsNull(
            String pendingRegistrationId,
            OtpPurpose purpose
    );

    Optional<OtpChallenge> findByUserIdAndPurposeAndConsumedAtIsNull(
            String userId,
            OtpPurpose purpose
    );

    List<OtpChallenge> findAllByUserIdAndPurpose(
            String userId,
            OtpPurpose purpose
    );
}
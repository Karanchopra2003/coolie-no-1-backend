package com.coolieno1.auth.repository;

import com.coolieno1.auth.document.PendingRegistration;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface PendingRegistrationRepository
        extends MongoRepository<PendingRegistration, String> {

    Optional<PendingRegistration> findByMobileNumber(String mobileNumber);

    Optional<PendingRegistration> findByOtpChallengeId(String otpChallengeId);

    long deleteByMobileNumber(String mobileNumber);
}
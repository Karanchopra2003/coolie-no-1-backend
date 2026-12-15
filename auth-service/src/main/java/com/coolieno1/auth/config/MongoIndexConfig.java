
package com.coolieno1.auth.config;

import com.coolieno1.auth.document.OtpChallenge;
import com.coolieno1.auth.document.PendingRegistration;
import com.coolieno1.auth.document.RefreshToken;
import com.coolieno1.auth.document.User;

import org.bson.Document;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;

import java.time.Duration;

@Configuration
public class MongoIndexConfig {

    @Bean
    ApplicationRunner createMongoIndexes(MongoTemplate mongoTemplate) {

        return args -> {

            // USERS COLLECTION

            // Each passenger must have a unique mobile number.
            mongoTemplate.indexOps(User.class).createIndex(
                    new Index()
                            .on("mobileNumber", Sort.Direction.ASC)
                            .unique()
                            .named("uk_users_mobile_number")
            );

            // Email is optional. Only documents with a string email
            // participate in this unique index.
            mongoTemplate.indexOps(User.class).createIndex(
                    new Index()
                            .on("email", Sort.Direction.ASC)
                            .unique()
                            .partial(
                                    PartialIndexFilter.of(
                                            new Document(
                                                    "email",
                                                    new Document("$type", "string")
                                            )
                                    )
                            )
                            .named("uk_users_email")
            );


            // PENDING REGISTRATIONS COLLECTION

            // Prevent two active pending registrations for the same mobile.
            mongoTemplate.indexOps(PendingRegistration.class).createIndex(
                    new Index()
                            .on("mobileNumber", Sort.Direction.ASC)
                            .unique()
                            .named("uk_pending_mobile_number")
            );

            // Automatically remove expired pending registrations.
            mongoTemplate.indexOps(PendingRegistration.class).createIndex(
                    new Index()
                            .on("expiresAt", Sort.Direction.ASC)
                            .expire(Duration.ZERO)
                            .named("ttl_pending_expires_at")
            );


            // OTP CHALLENGES COLLECTION

            // Find registration OTP challenges efficiently.
            mongoTemplate.indexOps(OtpChallenge.class).createIndex(
                    new Index()
                            .on("pendingRegistrationId", Sort.Direction.ASC)
                            .on("purpose", Sort.Direction.ASC)
                            .on("consumedAt", Sort.Direction.ASC)
                            .named("idx_otp_pending_purpose_consumed")
            );

            // Find login and password-reset challenges efficiently.
            mongoTemplate.indexOps(OtpChallenge.class).createIndex(
                    new Index()
                            .on("userId", Sort.Direction.ASC)
                            .on("purpose", Sort.Direction.ASC)
                            .on("consumedAt", Sort.Direction.ASC)
                            .named("idx_otp_user_purpose_consumed")
            );

            // Automatically remove expired OTP challenges.
            mongoTemplate.indexOps(OtpChallenge.class).createIndex(
                    new Index()
                            .on("expiresAt", Sort.Direction.ASC)
                            .expire(Duration.ZERO)
                            .named("ttl_otp_expires_at")
            );


            // REFRESH TOKENS COLLECTION

            // A token hash must be unique.
            mongoTemplate.indexOps(RefreshToken.class).createIndex(
                    new Index()
                            .on("tokenHash", Sort.Direction.ASC)
                            .unique()
                            .named("uk_refresh_token_hash")
            );

            // Find active sessions belonging to a user.
            mongoTemplate.indexOps(RefreshToken.class).createIndex(
                    new Index()
                            .on("userId", Sort.Direction.ASC)
                            .on("revokedAt", Sort.Direction.ASC)
                            .named("idx_refresh_user_revoked")
            );

            // Automatically remove expired refresh tokens.
            mongoTemplate.indexOps(RefreshToken.class).createIndex(
                    new Index()
                            .on("expiresAt", Sort.Direction.ASC)
                            .expire(Duration.ZERO)
                            .named("ttl_refresh_expires_at")
            );
        };
    }
}

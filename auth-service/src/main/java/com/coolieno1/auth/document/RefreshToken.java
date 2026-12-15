
package com.coolieno1.auth.document;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document(collection = "refresh_tokens")
public class RefreshToken {

    @Id
    private String id;

    private String userId;

    private String tokenHash;

    private Instant expiresAt;

    private Instant revokedAt;

    private String revocationReason;

    private Instant createdAt;
}

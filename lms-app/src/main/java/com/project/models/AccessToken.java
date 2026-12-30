package com.project.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

/**
 * Действующий вход мобильного приложения. Удалённая запись — отозванный токен.
 */
@Getter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "access_tokens")
public class AccessToken {

    /**
     * SHA-256 токена. Сам токен знает только приложение.
     */
    @Id
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * Отодвигается с каждым запросом, но не дальше предельного срока от {@link #createdAt}.
     */
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}

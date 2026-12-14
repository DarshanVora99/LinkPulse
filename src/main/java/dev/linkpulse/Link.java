package dev.linkpulse;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "links")
class Link {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 32)
    String code;

    @Column(nullable = false, length = 2048)
    String destination;
    Instant createdAt;
    Instant expiresAt;
    long clicks;

    protected Link() {}

    Link(String code, String destination, Instant createdAt, Instant expiresAt) {
        this.code = code;
        this.destination = destination;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }
}

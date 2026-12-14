package dev.linkpulse;

import jakarta.validation.constraints.*;
import java.time.Instant;

public record CreateLink(
    @NotBlank @Size(max = 2048) String url,
    @Pattern(regexp = "[a-z0-9_-]{3,32}", message = "use 3–32 lowercase letters, digits, underscores or hyphens")
    String alias,
    @Future Instant expiresAt
) {}

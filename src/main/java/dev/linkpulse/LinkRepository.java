package dev.linkpulse;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

interface LinkRepository extends JpaRepository<Link, Long> {
    Optional<Link> findByCode(String code);

    Page<Link> findByCodeContaining(String query, Pageable page);

    // Only update the requested field so a simultaneous click is never overwritten.
    @Transactional
    @Modifying
    @Query("update Link l set l.paused = :paused where l.code = :code")
    int setPaused(String code, boolean paused);

    // Increment inside the database so concurrent redirects cannot overwrite each other.
    @Transactional
    @Modifying
    @Query("update Link l set l.clicks = l.clicks + 1 where l.code = :code and l.paused = false")
    int countRedirect(String code);
}

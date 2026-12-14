package dev.linkpulse;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

interface LinkRepository extends JpaRepository<Link, Long> {
    Optional<Link> findByCode(String code);

    // Increment inside the database so concurrent redirects cannot overwrite each other.
    @Transactional
    @Modifying
    @Query("update Link l set l.clicks = l.clicks + 1 where l.code = :code")
    int countRedirect(String code);
}

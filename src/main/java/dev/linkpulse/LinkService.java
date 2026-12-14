package dev.linkpulse;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
class LinkService {
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private final SecureRandom random = new SecureRandom();
    private final LinkRepository links;

    LinkService(LinkRepository links) {
        this.links = links;
    }

    Link create(CreateLink request) {
        String url = validate(request.url());
        // Each save runs in its own repository transaction. The unique index decides races.
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = request.alias() == null ? generateCode() : request.alias();
            try {
                return links.saveAndFlush(new Link(code, url, Instant.now(), request.expiresAt()));
            } catch (DataIntegrityViolationException ex) {
                if (links.findByCode(code).isEmpty()) throw ex;
                if (request.alias() != null) {
                    throw new ResponseStatusException(CONFLICT, "That alias is already taken.");
                }
            }
        }
        throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Please retry creating your link.");
    }

    Link find(String code) {
        return links.findByCode(code)
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Link not found."));
    }

    Page<Link> search(String query, int page) {
        if (page < 0 || page > Integer.MAX_VALUE / 5 || query.length() > 32) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid page or search term.");
        }
        var request = PageRequest.of(page, 5, Sort.by("id").descending());
        return links.findByCodeContaining(query.strip().toLowerCase(Locale.ROOT), request);
    }

    Link setPaused(String code, boolean paused) {
        if ("EXPIRED".equals(find(code).status())) {
            throw new ResponseStatusException(GONE, "This link has expired.");
        }
        links.setPaused(code, paused);
        return find(code);
    }

    URI resolve(String code, boolean count) {
        Link link = find(code);
        if ("EXPIRED".equals(link.status())) {
            throw new ResponseStatusException(GONE, "This link has expired.");
        }
        if (link.paused || (count && links.countRedirect(code) == 0)) {
            throw new ResponseStatusException(NOT_FOUND, "This link is paused.");
        }
        return URI.create(link.destination);
    }

    private String generateCode() {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < 8; i++) result.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return result.toString();
    }

    private String validate(String value) {
        try {
            URI uri = URI.create(value);
            if (("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getRawUserInfo() == null && uri.getPort() <= 65535
                    && uri.toASCIIString().length() <= 2048) {
                return uri.toASCIIString();
            }
        } catch (IllegalArgumentException ignored) {
            // Malformed URI syntax uses the same response as unsupported schemes.
        }
        throw new ResponseStatusException(BAD_REQUEST, "Use a valid HTTP or HTTPS URL without credentials.");
    }
}

package dev.linkpulse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
public class LinkController {
    private final LinkService service;

    LinkController(LinkService service) {
        this.service = service;
    }

    public record Details(String code, String shortUrl, String url, long clicks,
                          Instant createdAt, Instant expiresAt) {
        static Details from(Link link) {
            String shortUrl = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/r/{code}").buildAndExpand(link.code).toUriString();
            return new Details(link.code, shortUrl, link.destination, link.clicks,
                               link.createdAt, link.expiresAt);
        }
    }

    @PostMapping("/api/links")
    public ResponseEntity<Details> create(@Valid @RequestBody CreateLink input) {
        Details result = Details.from(service.create(input));
        return ResponseEntity.created(URI.create("/api/links/" + result.code())).body(result);
    }

    @GetMapping("/api/links/{code}")
    public Details stats(@PathVariable String code) {
        return Details.from(service.find(code));
    }

    @GetMapping("/r/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code, HttpServletRequest request) {
        URI target = service.resolve(code, "GET".equals(request.getMethod()));
        return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noStore())
            .location(target).build();
    }
}

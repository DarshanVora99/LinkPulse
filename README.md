# LinkPulse

A Java 21 and Spring Boot URL shortener with custom aliases, optional expiry and click counts. Includes a browser UI, Swagger UI and a persistent local database.

![LinkPulse demo](demo.png)

## Run locally

Install JDK 21. The Maven wrapper downloads Maven and dependencies on the first run. From the project folder run one command.

| Platform | Start | Run tests |
|---|---|---|
| Windows PowerShell | `.\mvnw.cmd spring-boot:run` | `.\mvnw.cmd test` |
| macOS or Linux | `./mvnw spring-boot:run` | `./mvnw test` |

Open [LinkPulse](http://127.0.0.1:8080/) or [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html). Try creating a link to https://example.org, open the short link in a new tab and refresh the click count. H2 stores data in the ignored `data/` directory.

## API walkthrough

```bash
curl -i http://127.0.0.1:8080/api/links \
  -H 'Content-Type: application/json' \
  -d '{"url":"https://example.org/articles/java","alias":"java-guide"}'
curl -i http://127.0.0.1:8080/r/java-guide
curl http://127.0.0.1:8080/api/links/java-guide
```

| Endpoint | Behavior |
|---|---|
| POST /api/links | 201 with code, short URL, destination, clicks and timestamps. Invalid input returns 400 and a taken alias returns 409. |
| GET /r/{code} | 302 with a Location header. Unknown codes return 404 and expired codes return 410. |
| GET /api/links/{code} | 200 with metadata including clicks, even after expiry. Unknown codes return 404. |

Only HTTP and HTTPS destinations without embedded credentials are accepted. Omit `alias` for an eight-character random code or supply 3–32 lowercase letters, digits, hyphens or underscores. Optional `expiresAt` takes a future ISO 8601 timestamp such as `2035-01-01T00:00:00Z`.

## Design

- **LinkController** handles HTTP requests and maps entities to response records. **ApiErrors** returns structured problem details.
- **LinkService** checks destinations and expiry. A unique database constraint resolves competing alias requests. Generated codes retry on collision.
- **LinkRepository** uses Spring Data JPA. A single database update increments the counter to avoid losing concurrent clicks. Successful GET redirect requests count, including bots and repeat visits. HEAD and stats requests do not count.
- **LinkPulseTests** exercises the API through MockMvc with in-memory H2, including 30 requests across six worker threads.

## Optional MySQL profile

Create a database named `linkpulse`. Set environment variables `SPRING_PROFILES_ACTIVE=mysql`, `DB_USER` and `DB_PASSWORD`, then start normally. Override `DB_URL` for a different JDBC address. Hibernate updates the schema for local development.

## Scope

The service binds to loopback. Short links only work locally. Anyone with a code can view its destination and stats. Public hosting would require a trusted base URL, abuse controls, rate limits and a policy for malicious destinations. Never use private or sensitive URLs in demos.

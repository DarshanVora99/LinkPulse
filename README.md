# LinkPulse

**[Open the live demo](https://linkpulse-darshan.tanchord16.chatgpt.site/)**

The public demo uses the LinkPulse frontend with a Cloudflare Worker and D1. Each browser manages its own links. Demo links expire within 30 days and show the destination before continuing. The Java application below runs locally and redirects directly.

A Java 21 and Spring Boot URL shortener with custom aliases, optional expiry and click counts. Search your link history, pause redirects and resume them without losing clicks. The responsive frontend runs inside Spring Boot alongside Swagger UI and a persistent H2 database.

![LinkPulse demo](demo.png)

## Run locally

Install JDK 21. Clone the project or extract the [source ZIP](https://github.com/DarshanVora99/LinkPulse/archive/refs/heads/main.zip).

```sh
git clone https://github.com/DarshanVora99/LinkPulse.git
cd LinkPulse
```

No Node.js or separate database setup is needed. The Maven wrapper downloads Maven and dependencies on the first run. From the project folder run one command.

| Platform | Start | Run tests |
|---|---|---|
| Windows PowerShell | `.\mvnw.cmd spring-boot:run` | `.\mvnw.cmd test` |
| macOS or Linux | `./mvnw spring-boot:run` | `./mvnw test` |

Open [LinkPulse](http://127.0.0.1:8080/) or [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html). Try creating a link to https://example.org, open the short link in a new tab and refresh the click count. H2 stores data in the ignored `data/` directory.

## Try it in two minutes

1. Start the app and open [the frontend](http://127.0.0.1:8080/). Enter `http://127.0.0.1:8080/swagger-ui/index.html` and use a fresh alias such as `docs-demo`.
2. Click **Create short link** and then open the new link. Swagger should appear in a new tab.
3. Return to the dashboard and click **Refresh clicks**. You should see one click.
4. Copy the link and click **Pause**. Opening the copied address now returns 404. Click **Resume** to restore it. The original click count stays intact.
5. Search for part of the alias. Links are listed newest first, five per page. Expired links keep their stats and cannot be resumed.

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
| GET /r/{code} | 302 with a Location header. Unknown or paused codes return 404. Expired codes return 410. |
| GET /api/links/{code} | 200 with metadata including clicks, even after expiry. Unknown codes return 404. |
| GET /api/links?q=java&page=0 | Search by part of a code or alias. Returns items, total matches and page count. Both parameters are optional. |
| PATCH /api/links/{code} | Send `{"paused":true}` to pause or `{"paused":false}` to resume. Returns updated metadata. Expired links return 410. |

Only HTTP and HTTPS destinations without embedded credentials are accepted. Omit `alias` for an eight-character random code or supply 3–32 lowercase letters, digits, hyphens or underscores. Optional `expiresAt` takes a future ISO 8601 timestamp such as `2035-01-01T00:00:00Z`.

## How requests flow

Start in [index.html](src/main/resources/static/index.html) and [app.js](src/main/resources/static/app.js). The form sends JSON to the controller. Follow the Java classes in [src/main/java/dev/linkpulse](src/main/java/dev/linkpulse) in this order.


- **LinkController** handles HTTP requests and maps entities to response records. **ApiErrors** returns structured problem details.
- **LinkService** checks destinations and expiry. A unique database constraint resolves competing alias requests. Generated codes retry on collision.
- **LinkRepository** uses Spring Data JPA. A single database update increments the counter to avoid losing concurrent clicks. Successful GET redirect requests count, including bots and repeat visits. HEAD and stats requests do not count.
- **LinkPulseTests** exercises the API through MockMvc with in-memory H2, including 30 requests across six worker threads.

## Optional MySQL profile

Create a database named `linkpulse`. Set environment variables `SPRING_PROFILES_ACTIVE=mysql`, `DB_USER` and `DB_PASSWORD`, then start normally. Override `DB_URL` for a different JDBC address. Hibernate updates the schema for local development.

## Scope

The service binds to loopback. Short links only work locally. This is a single-user demo. Anyone who can reach the service can list and pause links. Do not expose it on a public interface without authentication and access controls. Public hosting would require a trusted base URL, abuse controls, rate limits and a policy for malicious destinations. Never use private or sensitive URLs in demos.

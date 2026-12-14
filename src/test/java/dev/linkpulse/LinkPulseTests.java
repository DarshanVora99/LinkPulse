package dev.linkpulse;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class LinkPulseTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired LinkRepository repository;
    static final String URL = "https://example.org/path?q=java&sort=new#top";

    ResultActions create(String url, String alias, Instant expiration) throws Exception {
        return mvc.perform(post("/api/links").contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsBytes(new CreateLink(url, alias, expiration))));
    }

    @Test void generatedLinkRedirectsAndCountsOnlyGet() throws Exception {
        String json = create(URL, null, null).andExpect(status().isCreated())
            .andExpect(jsonPath("$.clicks").value(0)).andReturn().getResponse().getContentAsString();
        String code = mapper.readTree(json).get("code").asText();
        org.junit.jupiter.api.Assertions.assertTrue(code.matches("[a-z0-9]{8}"));
        mvc.perform(head("/r/" + code)).andExpect(status().isFound());
        mvc.perform(get("/r/" + code)).andExpect(status().isFound()).andExpect(header().string("Location", URL));
        mvc.perform(get("/api/links/" + code)).andExpect(jsonPath("$.clicks").value(1));
    }

    @Test void aliasIsUnique() throws Exception {
        create(URL, "demo", null).andExpect(status().isCreated());
        create(URL, "demo", null).andExpect(status().isConflict());
    }

    @Test void rejectsInvalidInputs() throws Exception {
        for (String url : List.of("javascript:alert(1)", "ftp://example.org", "https://a:b@example.org", "bad url"))
            create(url, null, null).andExpect(status().isBadRequest());
        create(URL, "a b", null).andExpect(status().isBadRequest());
        create(URL, null, Instant.EPOCH).andExpect(status().isBadRequest());
    }

    @Test void expiredLinksKeepStats() throws Exception {
        repository.save(new Link("expired", URL, Instant.EPOCH, Instant.now().minusSeconds(1)));
        mvc.perform(get("/r/expired")).andExpect(status().isGone());
        mvc.perform(get("/api/links/expired")).andExpect(jsonPath("$.clicks").value(0));
    }

    @Test void missingLink() throws Exception {
        mvc.perform(get("/r/unknown")).andExpect(status().isNotFound());
    }

    @Test void concurrentClicksArePreserved() throws Exception {
        create(URL, "parallel", null).andExpect(status().isCreated());
        try (var pool = Executors.newFixedThreadPool(6)) {
            List<Future<MvcResult>> calls = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                calls.add(pool.submit(() -> mvc.perform(get("/r/parallel"))
                    .andExpect(status().isFound()).andReturn()));
            }
            for (var call : calls) call.get(15, TimeUnit.SECONDS);
        }
        mvc.perform(get("/api/links/parallel")).andExpect(jsonPath("$.clicks").value(30));
    }

    @Test void openApiIncludesRoutes() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/links'].post").exists());
    }

    ResultActions pause(String code, boolean paused) throws Exception {
        return mvc.perform(patch("/api/links/" + code).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of("paused", paused))));
    }

    @Test void pauseAndResumeKeepClicksAndAlias() throws Exception {
        create(URL, "guide", null).andExpect(status().isCreated());
        mvc.perform(get("/r/guide")).andExpect(status().isFound());
        pause("guide", true).andExpect(jsonPath("$.status").value("PAUSED"));
        mvc.perform(get("/r/guide")).andExpect(status().isNotFound());
        mvc.perform(head("/r/guide")).andExpect(status().isNotFound());
        create(URL, "guide", null).andExpect(status().isConflict());
        pause("guide", false).andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.clicks").value(1));
        mvc.perform(get("/r/guide")).andExpect(status().isFound());
        mvc.perform(get("/api/links/guide")).andExpect(jsonPath("$.clicks").value(2));
    }

    @Test void expiredLinksCannotBeResumed() throws Exception {
        repository.save(new Link("past", URL, Instant.EPOCH, Instant.EPOCH.plusSeconds(1)));
        pause("past", false).andExpect(status().isGone());
        mvc.perform(get("/api/links/past")).andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test void searchReturnsNewestMatchesFirstAndEscapesWildcards() throws Exception {
        for (int n = 0; n < 6; n++) create(URL, "book_" + n, null).andExpect(status().isCreated());
        create(URL, "books", null).andExpect(status().isCreated());
        mvc.perform(get("/api/links").param("q", "BOOK_"))
            .andExpect(jsonPath("$.total").value(6)).andExpect(jsonPath("$.pages").value(2))
            .andExpect(jsonPath("$.items.length()").value(5))
            .andExpect(jsonPath("$.items[0].code").value("book_5"));
        mvc.perform(get("/api/links?q=book_&page=1"))
            .andExpect(jsonPath("$.items[0].code").value("book_0"));
    }

    @Test void rejectsInvalidManagementRequests() throws Exception {
        mvc.perform(get("/api/links?page=-1")).andExpect(status().isBadRequest());
        pause("missing", true).andExpect(status().isNotFound());
        mvc.perform(patch("/api/links/missing").contentType(MediaType.APPLICATION_JSON)
            .content("{}")).andExpect(status().isBadRequest());
    }
}

package org.nurfet.tasktracker;

import org.junit.jupiter.api.BeforeEach;
import org.nurfet.config.AbstractIntegrationTest;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient.ResponseSpec;

import java.time.Duration;
import java.util.Map;

public abstract class AbstractApiTest extends AbstractIntegrationTest {

    protected static final String TASKS = "/api/v1/tasks";

    @Autowired
    private WebTestClient webTestClient;

    protected WebTestClient client;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void setUpClient() {
        client = webTestClient.mutate()
                .responseTimeout(Duration.ofSeconds(30))
                .build();
    }

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("""
            truncate tasks
            restart identity cascade
            """);
    }

    protected ResponseSpec get(String uri, Object... vars) {
        return client.get().uri(uri, vars).exchange();
    }

    protected ResponseSpec post(String uri, Object body, Object... vars) {
        return client.post().uri(uri, vars)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec put(String uri, Object body, Object... vars) {
        return client.put().uri(uri, vars)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec patch(String uri, Object body, Object... vars) {
        return client.patch().uri(uri, vars)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec delete(String uri, Object... vars) {
        return client.delete().uri(uri, vars).exchange();
    }

    protected Map<String, Object> bodyOf(ResponseSpec spec) {
        return spec.expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult().getResponseBody();
    }

    protected static long number(Map<String, Object> body, String field) {
        return ((Number)body.get(field)).longValue();
    }

    protected record ApiResult(int status, String type) {}

    protected ApiResult result(ResponseSpec spec) {
        var exchange = spec.expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult();
        Map<String, Object> body = exchange.getResponseBody();
        String type = body == null ? null : (String) body.get("type");

        return new ApiResult(exchange.getStatus().value(), type);
    }

    protected int status(ResponseSpec spec) {
        return spec.expectBody().returnResult().getStatus().value();
    }

    protected long createTask(
            String title,
            String description,
            TaskPriority priority
    ) {
        Map<String, Object> body = Map.of(
                "title", title,
                "description", description,
                "priority", priority
        );

        return number(
                bodyOf(post(TASKS, body)
                        .expectStatus().isCreated()),
                "id"
        );
    }

    protected long createTask(String title, String description) {
        return createTask(title, description, TaskPriority.MEDIUM);
    }
}

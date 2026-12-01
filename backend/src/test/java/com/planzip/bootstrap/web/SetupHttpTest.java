package com.planzip.bootstrap.web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SetupHttpTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = new JsonMapper();

    @LocalServerPort
    int port;

    @Test
    void setupConfirmsTheApplicationAndReturnsAServerGeneratedRequestId() throws Exception {
        var response = send("GET", "/api/setup");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json.readTree(response.body()))
                .isEqualTo(json.readTree("""
                        {"application":"plan.zip","status":"ready"}
                        """));
        UUID.fromString(response.headers().firstValue("X-Request-Id").orElseThrow());
    }

    @Test
    void unknownRoutesReturnNotFoundWithTheSameRequestIdInTheHeaderAndBody() throws Exception {
        var response = send("GET", "/api/unknown");

        assertProblem(response, 404);
        assertThat(json.readTree(response.body()).get("instance").asString()).isEqualTo("/api/unknown");
    }

    @Test
    void unsupportedMethodsPreserveTheMethodNotAllowedStatusAndAllowedMethods() throws Exception {
        var response = send("POST", "/api/setup");

        assertProblem(response, 405);
        assertThat(response.headers().firstValue("Allow").orElseThrow()).contains("GET");
    }

    private HttpResponse<String> send(String method, String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .header("X-Request-Id", "client-input")
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void assertProblem(HttpResponse<String> response, int status) {
        var body = json.readTree(response.body());
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow())
                .startsWith("application/problem+json");
        assertThat(body.get("status").asInt()).isEqualTo(status);
        assertThat(body.get("title").asString()).isNotBlank();
        var requestId = response.headers().firstValue("X-Request-Id").orElseThrow();
        UUID.fromString(requestId);
        assertThat(body.get("requestId").asString()).isEqualTo(requestId);
    }
}

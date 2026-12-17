package com.prova.support;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Thin JSON helper over {@link MockMvcTester} for multi-step integration tests. */
public final class ApiClient {

    private final MockMvcTester mvc;
    private final JsonMapper json;

    public ApiClient(MockMvcTester mvc, JsonMapper json) {
        this.mvc = mvc;
        this.json = json;
    }

    public record Response(int status, JsonNode body) {
    }

    /** Creates a guest and returns its token response. */
    public JsonNode guest() {
        Response r = post(null, "/v1/auth/guest", null);
        if (r.status() != 201) {
            throw new IllegalStateException("guest login failed: " + r.status());
        }
        return r.body();
    }

    public String guestToken() {
        return guest().get("accessToken").asString();
    }

    public Response get(String token, String uri) {
        return read(withAuth(mvc.get().uri(uri), token).exchange());
    }

    public Response post(String token, String uri, Object body) {
        var req = withAuth(mvc.post().uri(uri), token);
        if (body != null) {
            req = req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return read(req.exchange());
    }

    /** Unauthenticated POST with extra headers, e.g. for webhooks. */
    public Response postWithHeaders(String uri, java.util.Map<String, String> headers, Object body) {
        var req = mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        for (var h : headers.entrySet()) {
            req = req.header(h.getKey(), h.getValue());
        }
        return read(req.exchange());
    }

    public Response patch(String token, String uri, Object body) {
        return read(withAuth(mvc.patch().uri(uri), token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)).exchange());
    }

    public Response delete(String token, String uri) {
        return read(withAuth(mvc.delete().uri(uri), token).exchange());
    }

    public Response delete(String token, String uri, Object body) {
        return read(withAuth(mvc.delete().uri(uri), token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)).exchange());
    }

    private static MockMvcTester.MockMvcRequestBuilder withAuth(MockMvcTester.MockMvcRequestBuilder req,
            String token) {
        return token == null ? req : req.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private Response read(MvcTestResult result) {
        try {
            String raw = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
            return new Response(result.getResponse().getStatus(), raw.isBlank() ? null : json.readTree(raw));
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}

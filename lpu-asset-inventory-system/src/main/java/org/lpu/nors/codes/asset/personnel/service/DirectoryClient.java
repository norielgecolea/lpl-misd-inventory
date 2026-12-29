package org.lpu.nors.codes.asset.personnel.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.lpu.nors.codes.asset.config.DirectoryProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DirectoryClient {

    private final DirectoryProperties properties;
    private final RestClient restClient = RestClient.create();

    public DirectoryClient(DirectoryProperties properties) {
        this.properties = properties;
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public DirectoryPage<DirectoryEmployee> employees(String cursor) {
        JsonNode body = get("/api/sync/employees", cursor);
        List<DirectoryEmployee> records = new ArrayList<>();
        for (JsonNode node : body.path("records")) {
            records.add(new DirectoryEmployee(
                    node.path("sourceId").isNumber() ? node.path("sourceId").asLong() : null,
                    text(node, "employeeNo"),
                    text(node, "name"),
                    text(node, "lpuEmail"),
                    text(node, "department"),
                    text(node, "position"),
                    node.path("deleted").asBoolean(false)
            ));
        }
        return page(records, body);
    }

    public DirectoryPage<DirectoryDeletion> deletions(String cursor) {
        JsonNode body = get("/api/sync/deletions", cursor);
        List<DirectoryDeletion> records = new ArrayList<>();
        for (JsonNode node : body.path("records")) {
            records.add(new DirectoryDeletion(
                    text(node, "personType"),
                    node.path("sourceId").isNumber() ? node.path("sourceId").asLong() : null,
                    text(node, "personNo")
            ));
        }
        return page(records, body);
    }

    private JsonNode get(String path, String cursor) {
        int limit = Math.min(Math.max(properties.getPageSize(), 1), 1000);
        String base = properties.getBaseUrl().trim();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String url = base + path + "?limit=" + limit;
        if (cursor != null && !cursor.isBlank()) {
            url += "&cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8);
        }
        try {
            JsonNode body = restClient.get()
                    .uri(url)
                    .header("X-Sync-Api-Key", properties.getApiKey())
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Personnel directory returned an empty response");
            }
            return body;
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Personnel directory request failed");
        }
    }

    private static <T> DirectoryPage<T> page(List<T> records, JsonNode body) {
        String next = text(body, "nextCursor");
        return new DirectoryPage<>(records, next, body.path("hasMore").asBoolean(false));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text.trim();
    }

    public record DirectoryEmployee(
            Long sourceId,
            String employeeNo,
            String name,
            String lpuEmail,
            String department,
            String position,
            boolean deleted
    ) {
    }

    public record DirectoryDeletion(String personType, Long sourceId, String personNo) {
    }

    public record DirectoryPage<T>(List<T> records, String nextCursor, boolean hasMore) {
    }
}

package com.example.property.infraI;

import com.example.property.config.ServiceConfig;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class InfraiClient {
    private static final Pattern FAILED_ENVELOPE = Pattern.compile("\"ok\"\\s*:\\s*false\\b");
    private final ServiceConfig config;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    public InfraiClient(ServiceConfig config) { this.config = config; }

    public String flagValue(String key) { return get("/v1/flags/get_value/" + key, "value"); }
    public String userId(String userId) { return get("/v1/auth/user/get/" + userId, "user_id"); }

    private String get(String path, String field) {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(config.baseUrl() + path))
                    .timeout(Duration.ofSeconds(20)).header("Authorization", "Bearer " + config.apiKey())
                    .method("GET", HttpRequest.BodyPublishers.noBody()).build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                String body = response.body();
                if (response.statusCode() == 429 && attempt < 2) {
                    Thread.sleep(retryDelay(response, attempt));
                    continue;
                }
                if (FAILED_ENVELOPE.matcher(body).find()) throw new InfraiException(extract(body, "code"));
                if (response.statusCode() == 429) throw new InfraiException("HTTP_429");
                if (response.statusCode() >= 500) throw new IOException("Infrai transport status " + response.statusCode());
                return field.equals("value") ? extractValue(body) : extract(body, field);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new InfraiException("INTERRUPTED"); }
              catch (IOException e) { if (attempt == 2) throw new InfraiException(e.getMessage()); }
        }
        throw new InfraiException("REQUEST_FAILED");
    }
    private static long retryDelay(HttpResponse<?> response, int attempt) {
        long backoff = (1L << attempt) * 250L;
        String value = response.headers().firstValue("Retry-After").orElse("").trim();
        try {
            long seconds = Long.parseLong(value);
            if (seconds >= 0) return Math.max(backoff, Math.multiplyExact(seconds, 1000L));
        } catch (NumberFormatException | ArithmeticException ignored) { }
        try {
            long delay = Duration.between(java.time.Instant.now(),
                ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).toMillis();
            return Math.max(backoff, delay);
        } catch (DateTimeParseException | ArithmeticException ignored) {
            return backoff;
        }
    }
    private static String extract(String json, String field) {
        Matcher m = Pattern.compile("\\\"" + Pattern.quote(field) + "\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(json);
        return m.find() ? m.group(1) : "";
    }
    // Keep string values unquoted; preserve all other JSON values as JSON text.
    private static String extractValue(String json) {
        Matcher m = Pattern.compile("\"value\"\\s*:\\s*").matcher(json);
        if (!m.find()) return "";
        int start = m.end();
        boolean quoted = false;
        boolean escaped = false;
        int depth = 0;
        for (int end = start; end < json.length(); end++) {
            char c = json.charAt(end);
            if (quoted) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '"') {
                    quoted = false;
                    if (end > start && json.charAt(start) == '"' && depth == 0)
                        return json.substring(start + 1, end);
                }
            } else if (c == '"') quoted = true;
            else if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') {
                if (depth == 0) return json.substring(start, end).trim();
                if (--depth == 0) return json.substring(start, end + 1);
            } else if (c == ',' && depth == 0) return json.substring(start, end).trim();
        }
        return json.substring(start).trim();
    }
    public static final class InfraiException extends RuntimeException { public InfraiException(String m) { super(m); } }
}

package com.example.property;

import com.example.property.config.ServiceConfig;
import com.example.property.infraI.InfraiClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

public final class InfraiClientTest {
    private record Reply(int status, String body, String retryAfter) { }

    public static void main(String[] args) throws Exception {
        for (String value : new String[] { "true", "false", "42", "-1.25e+3", "null",
                "{}", "[]", "{\"nested\":[1,{\"text\":\"a,}\\\"b\"}]}", "[true,2,{\"x\":[]}]" }) {
            check(new Reply[] { new Reply(200, "{\"ok\":true,\"data\":{\"value\":" + value + "}}", null) },
                null, 0, value);
        }
        check(new Reply[] { new Reply(200, "{\"ok\":true,\"data\":{\"value\":\"\"}}", null) }, null, 0, "");
        for (String whitespace : new String[] { "", " ", "\n\t" }) {
            check(new Reply[] { new Reply(200, "{\"ok\":" + whitespace
                + "false,\"error\":{\"code\":\"DENIED\"}}", null) }, "DENIED", 0);
        }
        Reply success = new Reply(200, "{\"ok\":true,\"data\":{\"value\":\"enabled\"}}", null);
        check(new Reply[] { new Reply(429, "{\"ok\":false,\"error\":{\"code\":\"LIMIT\"}}", "1"),
            success }, null, 950);
        String date = ZonedDateTime.now(java.time.ZoneOffset.UTC).plusSeconds(3)
            .format(DateTimeFormatter.RFC_1123_DATE_TIME);
        check(new Reply[] { new Reply(429, "{}", date), success }, null, 1800);
        check(new Reply[] { new Reply(429, "{}", "invalid"), success }, null, 240);
        Reply limited = new Reply(429, "{\"ok\" : false,\"error\":{\"code\":\"LIMIT\"}}", "0");
        check(new Reply[] { limited, limited, limited }, "LIMIT", 700);
        Reply bare = new Reply(429, "{}", "0");
        check(new Reply[] { bare, bare, bare }, "HTTP_429", 700);
        System.out.println("failure envelopes and Retry-After verified");
    }

    private static void check(Reply[] replies, String error, long minimumMillis) throws Exception {
        check(replies, error, minimumMillis, "enabled");
    }

    private static void check(Reply[] replies, String error, long minimumMillis, String expected) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/", exchange -> {
            int index = calls.getAndIncrement();
            Reply reply = replies[Math.min(index, replies.length - 1)];
            if (reply.retryAfter() != null) exchange.getResponseHeaders().add("Retry-After", reply.retryAfter());
            byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(reply.status(), body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            var client = new InfraiClient(new ServiceConfig("test", "http://127.0.0.1:" + server.getAddress().getPort()));
            long start = System.nanoTime();
            try {
                String value = client.flagValue("test");
                if (error != null) throw new AssertionError("expected " + error);
                if (!expected.equals(value)) throw new AssertionError("unexpected value: " + value);
            } catch (InfraiClient.InfraiException e) {
                if (!e.getMessage().equals(error)) throw new AssertionError("unexpected error: " + e.getMessage());
            }
            if (calls.get() != replies.length) throw new AssertionError("unexpected request count: " + calls.get());
            if ((System.nanoTime() - start) / 1_000_000 < minimumMillis) throw new AssertionError("retry was too early");
        } finally { server.stop(0); }
    }
}

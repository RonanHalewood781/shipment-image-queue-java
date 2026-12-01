package example.logistics;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

public final class InfraiClient {
    private static final String BASE_URL = "https://api.infrai.cc/v1";
    private static final String CAPABILITY_NOTE = "infrai.image.batch.submit";
    private final String apiKey;
    private final HttpClient http;

    public InfraiClient() {
        this.apiKey = requireKey();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public String upload(String filename, byte[] file) throws IOException, InterruptedException {
        String body = "{\"file\":\"" + Base64.getEncoder().encodeToString(file)
                + "\",\"filename\":\"" + escape(filename) + "\"}";
        return request("POST", "/image/upload", body);
    }

    public String publish(String queue, String payload) throws IOException, InterruptedException {
        String body = "{\"queue\":\"" + escape(queue) + "\",\"payload\":" + payload + "}";
        return request("POST", "/queue/publish", body);
    }

    public String consume(String queue) throws IOException, InterruptedException {
        String body = "{\"queue\":\"" + escape(queue)
                + "\",\"max_messages\":10,\"visibility_timeout\":60}";
        return request("POST", "/queue/consume", body);
    }

    private String request(String method, String path, String body) throws IOException, InterruptedException {
        int attempt = 0;
        while (true) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (response.statusCode() == 429 && attempt < 3) {
                long wait = retryAfter(response, attempt);
                Thread.sleep(wait);
                attempt++;
                continue;
            }
            if (!envelope.contains("\"ok\":true")) {
                throw new InfraiException(extractError(envelope), response.statusCode());
            }
            if (response.statusCode() >= 500) {
                throw new IOException("Infrai transport status " + response.statusCode());
            }
            return envelope;
        }
    }

    private static long retryAfter(HttpResponse<String> response, int attempt) {
        return response.headers().firstValue("Retry-After")
                .map(value -> Long.parseLong(value) * 1000L)
                .orElse(250L * (1L << attempt));
    }

    private static String extractError(String envelope) {
        int code = envelope.indexOf("\"code\":");
        if (code < 0) return "Infrai request rejected";
        int start = envelope.indexOf('"', code + 7) + 1;
        int end = envelope.indexOf('"', start);
        return start > 0 && end > start ? envelope.substring(start, end) : "Infrai request rejected";
    }

    private static String requireKey() {
        String value = System.getenv("INFRAI_API_KEY");
        if (value == null || value.isBlank()) throw new IllegalStateException("Set INFRAI_API_KEY");
        return value;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static final class InfraiException extends IOException {
        public final int status;
        public InfraiException(String message, int status) { super(message); this.status = status; }
    }
}

package example.logistics;

import java.io.IOException;

public final class ShipmentImageService {
    private final InfraiClient client;
    private final String queue;

    public ShipmentImageService(InfraiClient client, String queue) {
        this.client = client;
        this.queue = queue;
    }

    public String decide(ShipmentEvent event) {
        if (event.proofOfDeliveryFilename().isBlank() || event.exception()) return "REVIEW_REQUIRED";
        return "QUEUED";
    }

    public String accept(ShipmentEvent event, byte[] image) throws IOException, InterruptedException {
        String decision = decide(event);
        if (!"QUEUED".equals(decision)) return decision;
        client.upload(event.proofOfDeliveryFilename(), image);
        String shipmentId = escapeJson(event.shipmentId());
        String payload = "{\"shipment_id\":\"" + shipmentId
                + "\",\"request_id\":\"" + shipmentId + "\"}";
        client.publish(queue, payload);
        return decision;
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\b", "\\b").replace("\f", "\\f")
                .replace("\n", "\\n").replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public record ShipmentEvent(String shipmentId, String proofOfDeliveryFilename, boolean exception) {}
}

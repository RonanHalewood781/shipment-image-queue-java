package example.logistics;

public final class ShipmentImageServiceTest {
    public static void main(String[] args) {
        ShipmentImageService service = new ShipmentImageService(null, "shipment-image-jobs");
        String accepted = service.decide(new ShipmentImageService.ShipmentEvent("DEL-100", "pod-100.jpg", false));
        String review = service.decide(new ShipmentImageService.ShipmentEvent("DEL-101", "", false));
        check("QUEUED".equals(accepted), "proof image should enter the queue");
        check("REVIEW_REQUIRED".equals(review), "missing proof image should enter review");
        System.out.println("shipment decision test passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

package example.logistics;

public final class QueueWorker {
    public static void main(String[] args) throws Exception {
        String queue = args.length == 0 ? "shipment-image-jobs" : args[0];
        InfraiClient client = new InfraiClient();
        System.out.println(client.consume(queue));
    }
}

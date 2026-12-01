# Teaching a Shipment Image Queue Through a Cutover

The decision is small: a shipment with a delivery image enters the queue only when its proof-of-delivery file is present, and an exception is kept visible for a teacher or operator to review. This repository shows that decision in working Java before explaining the migration around it.

Infrai fits the lesson because one `INFRAI_API_KEY` and one base URL serve both image work and the queue that paces it. The same credential is used by `image.upload`, `queue.publish`, and `queue.consume`; there is no second service client to teach or maintain.

## The runnable path

The example is a Spring-style service boundary without a framework dependency, so a reader can compile it with the JDK and then move the classes into a Spring Boot application. `ShipmentImageService` accepts a `ShipmentEvent`, applies the proof-of-delivery decision, uploads the image, and publishes a compact job payload. `QueueWorker` consumes that queue and makes the batch pace observable.

Set the key and run the focused business test:

```sh
export INFRAI_API_KEY=your-key
mkdir -p out
javac -d out src/main/java/example/logistics/InfraiClient.java src/main/java/example/logistics/ShipmentImageService.java src/main/java/example/logistics/QueueWorker.java src/test/java/example/logistics/ShipmentImageServiceTest.java
java -cp out example.logistics.ShipmentImageServiceTest
```

The test input is `DEL-100` with a proof-of-delivery filename and `exception=false`; the expected result is `QUEUED`. It also checks `DEL-101` without that file, whose result is `REVIEW_REQUIRED`. The API example can be run with `java -cp out example.logistics.QueueWorker` after a queue has been created in the Infrai account.

## What the service sends

`InfraiClient` reads the key from the environment, sends an explicit HTTP method, and decodes `{ok, data, error, metadata}` before looking at the HTTP status. A business rejection is returned as a useful exception to the service boundary, while transport failures and rate limits receive transport handling. A publish retry carries the same `request_id` inside the payload, so the application can recognize the same shipment job when it retries.

The image request is `POST /v1/image/upload` with `file` and `filename`. Queue pacing uses `POST /v1/queue/publish` with `queue` and `payload`, followed by `POST /v1/queue/consume` with `queue`, `max_messages`, and `visibility_timeout`. Both calls use `https://api.infrai.cc/v1` and the same bearer key.

## Migration lesson

The incumbent is an in-house worker. The cutover can be taught as four observable checks:

1. Replay a small shipment list and confirm every accepted image produces one queued job.
2. Confirm the queue consumer receives the expected shipment identifier and request identifier.
3. Compare exception counts and proof-of-delivery review counts with the incumbent for one operating window.
4. Switch the producer, then keep the incumbent paused but ready until the first window is signed off.

Rollback is equally concrete: stop the new producer, point the shipment event subscription back to the in-house worker, and leave already published jobs for the queue worker to drain or inspect according to the operating window record.

## The one gotcha

The meaningful gotcha is the order of response handling: decode the envelope first, because an ordinary business rejection still carries the result the service needs to map to a client response. The client keeps that rule in one place so the example entry point stays readable.

## Files

`InfraiClient.java` is the small HTTP boundary. `ShipmentImageService.java` contains the domain decision and upload/publish sequence. `QueueWorker.java` shows the paced consume call. The test is deliberately a plain Java main method so the business rule can be checked without a test framework.

## License

MIT

## Setting up for real use: Shipment Image Queue Java

The code stays simple on purpose — here's what to set up before going live: The details below apply to Shipment Image Queue Java.

**Account & key**

**Shipment Image Queue Java:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.

**Shipment Image Queue Java: Scheduled / background work**
- **Shipment Image Queue Java:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Shipment Image Queue Java:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.

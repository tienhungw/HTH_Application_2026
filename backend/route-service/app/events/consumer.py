"""Kafka consumer (aiokafka) chạy trong lifespan. Commit offset sau khi xử lý xong; lỗi thì thử lại 3 lần (1, 2, 4 giây),
vẫn lỗi thì gửi nguyên message sang <topic>.DLT rồi commit (giống DefaultErrorHandler của các service Java)."""
import asyncio
import json
import logging

from aiokafka import AIOKafkaConsumer, AIOKafkaProducer, TopicPartition

from app.events import handlers

log = logging.getLogger(__name__)

RETRY_DELAYS_S = (1, 2, 4)
DLT_SUFFIX = ".DLT"
# Kafka chưa sẵn sàng (vd. Docker khởi động lại, route-service lên trước Kafka): kết nối lại nền, chờ tăng dần
RECONNECT_MIN_S = 5
RECONNECT_MAX_S = 60


class EventConsumer:
    def __init__(self, settings, pool):
        self.settings = settings
        self.pool = pool
        self.consumer: AIOKafkaConsumer | None = None
        self.producer: AIOKafkaProducer | None = None
        self._task: asyncio.Task | None = None

    async def start(self) -> None:
        """Không chặn khởi động: kết nối và đọc message ở task nền, lỗi kết nối thì thử lại mãi."""
        self._task = asyncio.create_task(self._run_forever(), name="kafka-consumer")

    async def stop(self) -> None:
        if self._task:
            self._task.cancel()
            try:
                await self._task
            except (asyncio.CancelledError, Exception):  # noqa: BLE001
                pass
        await self._close_clients()

    async def _close_clients(self) -> None:
        for client in (self.consumer, self.producer):
            if client is not None:
                try:
                    await client.stop()
                except Exception:  # noqa: BLE001
                    pass
        self.consumer = self.producer = None

    async def _connect(self) -> None:
        servers = self.settings.kafka_bootstrap_servers
        self.consumer = AIOKafkaConsumer(*handlers.TOPICS, bootstrap_servers=servers,
                                         group_id=self.settings.kafka_group_id, enable_auto_commit=False,
                                         auto_offset_reset="earliest")
        self.producer = AIOKafkaProducer(bootstrap_servers=servers)
        await self.consumer.start()
        await self.producer.start()
        log.info("Kafka consumer started: %s", ", ".join(handlers.TOPICS))

    async def _run_forever(self) -> None:
        delay = RECONNECT_MIN_S
        while True:
            try:
                await self._connect()
                delay = RECONNECT_MIN_S
                await self._loop()
            except asyncio.CancelledError:
                raise
            except Exception as exc:  # noqa: BLE001 - Kafka lỗi không được làm dừng service
                log.warning("Kafka consumer unavailable (%s: %s); retrying in %d s", type(exc).__name__, exc, delay)
            await self._close_clients()
            await asyncio.sleep(delay)
            delay = min(RECONNECT_MAX_S, delay * 2)

    async def _loop(self) -> None:
        async for message in self.consumer:
            await self.process(message)
            await self.consumer.commit({TopicPartition(message.topic, message.partition): message.offset + 1})

    def _handle_sync(self, topic: str, envelope: dict) -> bool:
        with self.pool.connection() as conn:
            try:
                return handlers.handle(conn, topic, envelope)
            except Exception:
                conn.rollback()
                raise

    async def process(self, message) -> None:
        try:
            envelope = json.loads(message.value)
        except (ValueError, TypeError):
            log.error("Invalid JSON on %s offset %d; sending to DLT", message.topic, message.offset)
            await self._dead_letter(message)
            return
        for attempt, delay in enumerate((0, *RETRY_DELAYS_S), start=1):
            if delay:
                await asyncio.sleep(delay)
            try:
                await asyncio.to_thread(self._handle_sync, message.topic, envelope)
                return
            except Exception as exc:  # noqa: BLE001
                log.warning("Handling %s event %s failed (attempt %d): %s", message.topic, envelope.get("eventId"),
                            attempt, exc)
        log.error("Event %s on %s failed after retries; sending to DLT", envelope.get("eventId"), message.topic)
        await self._dead_letter(message)

    async def _dead_letter(self, message) -> None:
        try:
            await self.producer.send_and_wait(message.topic + DLT_SUFFIX, value=message.value, key=message.key,
                                              headers=list(message.headers or []))
        except Exception:  # noqa: BLE001
            log.exception("Cannot publish to %s%s", message.topic, DLT_SUFFIX)

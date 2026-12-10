package com.example.trainingnutrition.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(
        name = "spring.kafka.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class OutboxProcessor {

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> outboxKafkaTemplate;

    @Scheduled(fixedDelay = 3000)
    @Transactional
    public void processOutbox() {
        List<OutboxEvent> pending = outboxEventRepository
                .findByStatusOrderByCreatedAt(OutboxEvent.Status.PENDING, org.springframework.data.domain.PageRequest.of(0, 50));
        for (OutboxEvent event : pending) {
            try {
                outboxKafkaTemplate.send(event.getTopic(), event.getKey(), event.getPayload()).get();
                event.setStatus(OutboxEvent.Status.SENT);
                event.setProcessedAt(LocalDateTime.now());
                outboxEventRepository.save(event);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Outbox publishing interrupted", e);
            } catch (Exception e) {
                log.error("Error sending outbox event {} (errorType={})",
                        event.getId(), e.getClass().getSimpleName());
                event.setStatus(OutboxEvent.Status.FAILED);
                outboxEventRepository.save(event);
            }
        }
    }
}
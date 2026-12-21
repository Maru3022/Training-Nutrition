package com.example.trainingnutrition.outbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxClaimServiceTest {

    @Mock
    private OutboxEventRepository repository;

    @InjectMocks
    private OutboxClaimService service;

    @Test
    void failedEventIsScheduledForRetryWithBackoff() {
        OutboxEvent event = processingEvent(1, 5);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));

        boolean updated = service.markFailed(1L, "claim-1", new IllegalStateException("broker unavailable"));

        assertThat(updated).isTrue();
        assertThat(event.getStatus()).isEqualTo(OutboxEvent.Status.RETRY_WAIT);
        assertThat(event.getNextRetryAt()).isAfter(LocalDateTime.now());
        assertThat(event.getClaimToken()).isNull();
        assertThat(event.getLockedUntil()).isNull();
        assertThat(event.getLastError()).contains("broker unavailable");
        verify(repository).save(event);
    }

    @Test
    void exhaustedRetriesMoveEventToDead() {
        OutboxEvent event = processingEvent(5, 5);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));

        boolean updated = service.markFailed(1L, "claim-1", new IllegalStateException("broker unavailable"));

        assertThat(updated).isTrue();
        assertThat(event.getStatus()).isEqualTo(OutboxEvent.Status.DEAD);
        assertThat(event.getNextRetryAt()).isNull();
        verify(repository).save(event);
    }

    @Test
    void staleClaimCannotMarkEventAsSent() {
        OutboxEvent event = processingEvent(1, 5);
        event.setClaimToken("new-claim");
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));

        boolean updated = service.markSent(1L, "old-claim");

        assertThat(updated).isFalse();
        assertThat(event.getStatus()).isEqualTo(OutboxEvent.Status.PROCESSING);
        verify(repository, never()).save(event);
    }

    private OutboxEvent processingEvent(int retryCount, int maxRetries) {
        OutboxEvent event = new OutboxEvent();
        event.setId(1L);
        event.setStatus(OutboxEvent.Status.PROCESSING);
        event.setRetryCount(retryCount);
        event.setMaxRetries(maxRetries);
        event.setClaimToken("claim-1");
        event.setLockedUntil(LocalDateTime.now().plusSeconds(60));
        return event;
    }
}
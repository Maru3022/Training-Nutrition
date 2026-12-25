package com.example.trainingnutrition.saga;

import com.example.trainingnutrition.domain.jpa.UserNutritionProfile;
import com.example.trainingnutrition.outbox.OutboxEvent;
import com.example.trainingnutrition.outbox.OutboxEventRepository;
import com.example.trainingnutrition.repository.jpa.UserNutritionProfileRepository;
import com.example.trainingnutrition.service.nutrition.KbjuCalculatorService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SagaNutritionCommandListener {

    private static final String STEP = "NUTRITION";

    private final UserNutritionProfileRepository profileRepository;
    private final KbjuCalculatorService kbjuCalculatorService;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final SagaCommandInbox commandInbox;

    @KafkaListener(topics = "saga-nutrition-command", containerFactory = "sagaKafkaListenerContainerFactory",
            groupId = "nutrition-service-saga")
    @Transactional
    public void onCommand(SagaCommandEvent event) {
        log.info("Received saga-nutrition-command: sagaId={}, status={}", event.getSagaId(), event.getStatus());
        SagaCommandInbox.Claim claim = commandInbox.claim(event, STEP);
        if (claim.duplicate()) {
            persistResponse(event.getSagaId(), claim.responsePayload());
            return;
        }

        if ("ROLLBACK".equals(event.getStatus())) {
            handleRollback(event, claim.temporal());
            return;
        }

        if (!"EXECUTE".equals(event.getStatus())) {
            return;
        }

        Map<String, Object> data = event.getData();
        String userId = data != null ? String.valueOf(data.get("userId")) : null;
        if (userId == null || "null".equals(userId)) {
            publishResponse(event, "FAILED", Map.of("reason", "userId missing in payload"));
            return;
        }

        java.util.Optional<UserNutritionProfile> existing = profileRepository.findByUserId(userId);
        boolean created = existing.isEmpty();
        UserNutritionProfile profile = existing
                .orElseGet(() -> profileRepository.save(kbjuCalculatorService.buildDefaultProfile(userId)));

        Map<String, Object> responseData = new HashMap<>();
        responseData.put("profileId", profile.getId());
        responseData.put("created", created);

        publishResponse(event, "SUCCESS", responseData);
    }

    private void handleRollback(SagaCommandEvent event, boolean temporal) {
        Map<String, Object> data = event.getData();
        Object profileIdRaw = data != null ? data.get("profileId") : null;
        if (temporal) {
            String executedResponse = commandInbox.findResponse(
                    event.getSagaId() + ":" + STEP + ":EXECUTE");
            if (executedResponse != null) {
                try {
                    SagaResponseEvent response = objectMapper.readValue(executedResponse, SagaResponseEvent.class);
                    Map<String, Object> result = response.getData();
                    Object created = result == null ? null : result.get("created");
                    profileIdRaw = result == null || !Boolean.TRUE.equals(created)
                            ? null : result.get("profileId");
                } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                    throw new IllegalStateException("Stored NUTRITION outcome is invalid", e);
                }
            } else {
                profileIdRaw = null;
            }
        }
        if (profileIdRaw != null) {
            Long profileId = Long.valueOf(profileIdRaw.toString());
            profileRepository.deleteById(profileId);
            log.info("Nutrition profile {} deleted as compensation for saga {}", profileId, event.getSagaId());
        }
        publishResponse(event, "ROLLBACK_DONE", null);
    }

    private void publishResponse(SagaCommandEvent command, String status, Map<String, Object> data) {
        try {
            SagaResponseEvent response = new SagaResponseEvent();
            response.setEventId(UUID.randomUUID().toString());
            response.setSagaId(command.getSagaId());
            response.setStep(STEP);
            response.setStatus(status);
            response.setData(data);
            response.setCommandId(command.getCommandId());
            response.setOperation(command.getOperation());
            response.setEventVersion(command.getEventVersion());
            response.setErrorCode("FAILED".equals(status) ? "COMMAND_REJECTED" : null);

            String payload = objectMapper.writeValueAsString(response);
            persistResponse(command.getSagaId(), payload);
            if (command.getCommandId() != null) {
                commandInbox.complete(command.getCommandId(), payload);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to persist saga-nutrition-response", e);
        }
    }

    private void persistResponse(String sagaId, String payload) {
        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setTopic("saga-nutrition-response");
        outboxEvent.setKey(sagaId);
        outboxEvent.setPayload(payload);
        outboxEventRepository.save(outboxEvent);
    }
}
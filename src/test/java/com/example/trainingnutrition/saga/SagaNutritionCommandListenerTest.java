package com.example.trainingnutrition.saga;

import com.example.trainingnutrition.domain.jpa.UserNutritionProfile;
import com.example.trainingnutrition.outbox.OutboxEventRepository;
import com.example.trainingnutrition.repository.jpa.UserNutritionProfileRepository;
import com.example.trainingnutrition.service.nutrition.KbjuCalculatorService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SagaNutritionCommandListenerTest {

    @Mock
    private UserNutritionProfileRepository profileRepository;

    @Mock
    private KbjuCalculatorService kbjuCalculatorService;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private SagaCommandInbox commandInbox;

    private SagaNutritionCommandListener listener;

    @BeforeEach
    void setUp() throws Exception {
        listener = new SagaNutritionCommandListener(
                profileRepository, kbjuCalculatorService, outboxEventRepository, objectMapper, commandInbox);
        when(objectMapper.writeValueAsString(any(SagaResponseEvent.class))).thenReturn("{}");
    }

    @Test
    void sendsOnlyCompensationMetadataInSagaResponse() throws Exception {
        SagaCommandEvent command = new SagaCommandEvent();
        command.setEventId("event-1");
        command.setSagaId("saga-1");
        command.setStep("NUTRITION");
        command.setStatus("EXECUTE");
        command.setCommandId("saga-1:NUTRITION:EXECUTE");
        command.setOperation("EXECUTE");
        command.setEventVersion(1);
        command.setData(Map.of("userId", "user-1"));

        UserNutritionProfile profile = new UserNutritionProfile();
        profile.setId(42L);
        profile.setUserId("user-1");
        profile.setDailyCalories(2200);
        profile.setProteinG(165.0);
        profile.setFatG(61.1);
        profile.setCarbsG(247.5);
        when(commandInbox.claim(command, "NUTRITION"))
                .thenReturn(new SagaCommandInbox.Claim(true, false, null));
        when(profileRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(kbjuCalculatorService.buildDefaultProfile("user-1")).thenReturn(profile);
        when(profileRepository.save(profile)).thenReturn(profile);

        listener.onCommand(command);

        ArgumentCaptor<SagaResponseEvent> responseCaptor = ArgumentCaptor.forClass(SagaResponseEvent.class);
        verify(objectMapper).writeValueAsString(responseCaptor.capture());
        SagaResponseEvent response = responseCaptor.getValue();
        assertEquals("SUCCESS", response.getStatus());
        assertEquals(command.getCommandId(), response.getCommandId());
        assertEquals(Map.of("profileId", 42L, "created", true), response.getData());
    }

    @Test
    void temporalCompensationDeletesOnlyProfileCreatedByExecuteCommand() throws Exception {
        SagaCommandEvent command = compensationCommand("saga-2");
        when(commandInbox.claim(command, "NUTRITION"))
                .thenReturn(new SagaCommandInbox.Claim(true, false, null));
        SagaResponseEvent executed = new SagaResponseEvent();
        executed.setData(Map.of("profileId", 19L, "created", true));
        when(commandInbox.findResponse("saga-2:NUTRITION:EXECUTE")).thenReturn("{stored}");
        when(objectMapper.readValue("{stored}", SagaResponseEvent.class)).thenReturn(executed);

        listener.onCommand(command);

        verify(profileRepository).deleteById(19L);
        ArgumentCaptor<SagaResponseEvent> responseCaptor = ArgumentCaptor.forClass(SagaResponseEvent.class);
        verify(objectMapper).writeValueAsString(responseCaptor.capture());
        assertEquals("ROLLBACK_DONE", responseCaptor.getValue().getStatus());
        verify(commandInbox).complete(eq(command.getCommandId()), any());
    }

    @Test
    void temporalCompensationRetainsPreexistingProfile() throws Exception {
        SagaCommandEvent command = compensationCommand("saga-3");
        when(commandInbox.claim(command, "NUTRITION"))
                .thenReturn(new SagaCommandInbox.Claim(true, false, null));
        SagaResponseEvent executed = new SagaResponseEvent();
        executed.setData(Map.of("profileId", 20L, "created", false));
        when(commandInbox.findResponse("saga-3:NUTRITION:EXECUTE")).thenReturn("{stored}");
        when(objectMapper.readValue("{stored}", SagaResponseEvent.class)).thenReturn(executed);

        listener.onCommand(command);

        verify(profileRepository, never()).deleteById(any());
        ArgumentCaptor<SagaResponseEvent> responseCaptor = ArgumentCaptor.forClass(SagaResponseEvent.class);
        verify(objectMapper).writeValueAsString(responseCaptor.capture());
        assertEquals("ROLLBACK_DONE", responseCaptor.getValue().getStatus());
    }

    private SagaCommandEvent compensationCommand(String sagaId) {
        SagaCommandEvent command = new SagaCommandEvent();
        command.setEventId("event-rollback");
        command.setSagaId(sagaId);
        command.setStep("NUTRITION");
        command.setStatus("ROLLBACK");
        command.setCommandId(sagaId + ":NUTRITION:ROLLBACK");
        command.setOperation("COMPENSATE");
        command.setEventVersion(1);
        command.setData(Map.of());
        return command;
    }
}

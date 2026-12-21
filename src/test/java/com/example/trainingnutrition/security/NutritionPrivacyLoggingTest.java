package com.example.trainingnutrition.security;

import com.example.trainingnutrition.repository.jpa.NutritionResultRepository;
import com.example.trainingnutrition.saga.NutritionCalculateEvent;
import com.example.trainingnutrition.saga.NutritionResponseEvent;
import com.example.trainingnutrition.saga.NutritionSagaConsumer;
import com.example.trainingnutrition.service.messaging.KafkaProducerService;
import com.example.trainingnutrition.service.nutrition.NutritionCalculationService;
import com.example.trainingnutrition.service.nutrition.KbjuCalculatorService;
import com.example.trainingnutrition.service.tracking.TrainingService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.support.Acknowledgment;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class NutritionPrivacyLoggingTest {

    @Test
    void workoutLogsDoNotIncludeUserOrExerciseDetails(CapturedOutput output) {
        KafkaProducerService producer = mock(KafkaProducerService.class);
        TrainingService trainingService = new TrainingService(producer);

        trainingService.logWorkout("private-user-id", "private-exercise", 37);

        assertThat(output).doesNotContain("private-user-id", "private-exercise");
        verify(producer).sendMessage(
                "training-topic",
                "User private-user-id finished 37 min of private-exercise");
    }

    @Test
    void failedNutritionCalculationDoesNotLogOrReturnExceptionDetails(CapturedOutput output) {
        NutritionCalculationService calculationService = mock(NutritionCalculationService.class);
        NutritionResultRepository resultRepository = mock(NutritionResultRepository.class);
        KafkaProducerService producer = mock(KafkaProducerService.class);
        when(resultRepository.existsByCorrelationId("correlation-123")).thenReturn(false);
        when(calculationService.calculate(anyDouble(), anyDouble(), anyInt(), anyDouble()))
                .thenThrow(new IllegalStateException("private-error-detail"));

        NutritionCalculateEvent event = new NutritionCalculateEvent();
        event.setCorrelationId("correlation-123");
        event.setUserId("private-user-id");
        event.setWeight(70);
        event.setHeight(170);
        event.setAge(30);
        event.setActivityLevel(1.3);

        NutritionSagaConsumer consumer = new NutritionSagaConsumer(
                calculationService, new KbjuCalculatorService(), resultRepository, producer);
        consumer.handleCalculate(
                new ConsumerRecord<>("nutrition", 0, 1L, "correlation-123", event),
                mock(Acknowledgment.class));

        assertThat(output).doesNotContain("private-user-id", "private-error-detail");
        ArgumentCaptor<Object> responseCaptor = ArgumentCaptor.forClass(Object.class);
        verify(producer).sendMessage(eq("saga.nutrition.response"), responseCaptor.capture());
        assertThat(((NutritionResponseEvent) responseCaptor.getValue()).getErrorMessage())
                .isEqualTo("Nutrition calculation failed");
    }
}

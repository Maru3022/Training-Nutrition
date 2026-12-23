package com.example.trainingnutrition.saga;

import com.example.trainingnutrition.domain.jpa.NutritionResult;
import com.example.trainingnutrition.domain.jpa.UserNutritionProfile;
import com.example.trainingnutrition.dto.NutritionDTO;
import com.example.trainingnutrition.repository.jpa.NutritionResultRepository;
import com.example.trainingnutrition.service.messaging.KafkaProducerService;
import com.example.trainingnutrition.service.nutrition.KbjuCalculatorService;
import com.example.trainingnutrition.service.nutrition.NutritionCalculationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NutritionSagaConsumerTest {

    @Mock
    private NutritionCalculationService calculationService;

    @Mock
    private KbjuCalculatorService kbjuCalculatorService;

    @Mock
    private NutritionResultRepository nutritionResultRepository;

    @Mock
    private KafkaProducerService kafkaProducerService;

    @InjectMocks
    private NutritionSagaConsumer consumer;

    @Test
    void missingMeasurementsUseBaselineInsteadOfPersistingZeroNutrition() {
        NutritionCalculateEvent event = new NutritionCalculateEvent();
        event.setCorrelationId("correlation-1");
        event.setUserId("user-1");

        UserNutritionProfile baseline = new UserNutritionProfile();
        baseline.setDailyCalories(2200);
        baseline.setProteinG(165.0);
        baseline.setFatG(61.1);
        baseline.setCarbsG(247.5);

        when(nutritionResultRepository.existsByCorrelationId("correlation-1")).thenReturn(false);
        when(kbjuCalculatorService.buildDefaultProfile("user-1")).thenReturn(baseline);
        Acknowledgment acknowledgment = mock(Acknowledgment.class);

        consumer.handleCalculate(record(event), acknowledgment);

        ArgumentCaptor<NutritionResult> resultCaptor = ArgumentCaptor.forClass(NutritionResult.class);
        verify(nutritionResultRepository).save(resultCaptor.capture());
        assertThat(resultCaptor.getValue().getCalories()).isEqualTo(2200.0);
        assertThat(resultCaptor.getValue().getProteins()).isEqualTo(165.0);
        assertThat(resultCaptor.getValue().getFats()).isEqualTo(61.1);
        assertThat(resultCaptor.getValue().getCarbohydrates()).isEqualTo(247.5);

        ArgumentCaptor<NutritionResponseEvent> responseCaptor =
                ArgumentCaptor.forClass(NutritionResponseEvent.class);
        verify(kafkaProducerService).sendMessage(eq("saga.nutrition.response"), responseCaptor.capture());
        assertThat(responseCaptor.getValue().getSuccess()).isTrue();
        assertThat(responseCaptor.getValue().getCalories()).isEqualTo(2200.0);
        verify(calculationService, never()).calculate(anyDouble(), anyDouble(), anyInt(), any());
        verify(acknowledgment).acknowledge();
    }

    @Test
    void completeMeasurementsUsePersonalizedCalculation() {
        NutritionCalculateEvent event = new NutritionCalculateEvent();
        event.setCorrelationId("correlation-2");
        event.setUserId("user-2");
        event.setWeight(70.0);
        event.setHeight(175.0);
        event.setAge(30);
        event.setActivityLevel(1.55);

        when(nutritionResultRepository.existsByCorrelationId("correlation-2")).thenReturn(false);
        when(calculationService.calculate(70.0, 175.0, 30, 1.55))
                .thenReturn(new NutritionDTO(2200.0, 126.0, 61.1, 268.5));
        Acknowledgment acknowledgment = mock(Acknowledgment.class);

        consumer.handleCalculate(record(event), acknowledgment);

        verify(calculationService).calculate(70.0, 175.0, 30, 1.55);
        verify(kbjuCalculatorService, never()).buildDefaultProfile(any());
        verify(nutritionResultRepository).save(any(NutritionResult.class));
        verify(kafkaProducerService).sendMessage(eq("saga.nutrition.response"), any(NutritionResponseEvent.class));
        verify(acknowledgment).acknowledge();
    }

    @Test
    void duplicateCorrelationIdIsAcknowledgedWithoutRecalculation() {
        NutritionCalculateEvent event = new NutritionCalculateEvent();
        event.setCorrelationId("correlation-3");
        event.setUserId("user-3");
        when(nutritionResultRepository.existsByCorrelationId("correlation-3")).thenReturn(true);
        Acknowledgment acknowledgment = mock(Acknowledgment.class);

        consumer.handleCalculate(record(event), acknowledgment);

        verify(calculationService, never()).calculate(anyDouble(), anyDouble(), anyInt(), any());
        verify(kbjuCalculatorService, never()).buildDefaultProfile(any());
        verify(kafkaProducerService, never()).sendMessage(anyString(), any());
        verify(acknowledgment).acknowledge();
    }

    private ConsumerRecord<String, NutritionCalculateEvent> record(NutritionCalculateEvent event) {
        return new ConsumerRecord<>("saga.nutrition.calculate", 0, 0L, event.getCorrelationId(), event);
    }
}
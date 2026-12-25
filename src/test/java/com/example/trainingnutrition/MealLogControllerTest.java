package com.example.trainingnutrition;

import com.example.trainingnutrition.controller.MealLogController;
import com.example.trainingnutrition.domain.jpa.MealLog;
import com.example.trainingnutrition.service.tracking.MealLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class MealLogControllerTest {
    @Mock
    private MealLogService mealLogService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new MealLogController(mealLogService)).build();
    }

    @Test
    void createMealLogUsesValidatedDataAndHeaderIdentity() throws Exception {
        when(mealLogService.saveLog(any(MealLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/v1/meal-logs")
                        .header("X-User-Id", "user-123")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "foodName": "Oatmeal",
                                  "calories": 350,
                                  "protein": 12.5,
                                  "carbs": 55.0,
                                  "fats": 8.0
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.foodName").value("Oatmeal"))
                .andExpect(jsonPath("$.userId").value("user-123"));

        ArgumentCaptor<MealLog> mealLogCaptor = ArgumentCaptor.forClass(MealLog.class);
        verify(mealLogService).saveLog(mealLogCaptor.capture());
        assertEquals("user-123", mealLogCaptor.getValue().getUserId());
        assertEquals(350, mealLogCaptor.getValue().getCalories());
    }

    @Test
    void createMealLogRejectsBlankFoodNameAndNegativeNutritionValues() throws Exception {
        String baseFields = """
                "calories": 350,
                "protein": 12.5,
                "carbs": 55.0,
                "fats": 8.0
                """;

        mockMvc.perform(post("/api/v1/meal-logs")
                        .header("X-User-Id", "user-123")
                        .contentType(APPLICATION_JSON)
                        .content("{\"foodName\":\"  \"," + baseFields + "}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/meal-logs")
                        .header("X-User-Id", "user-123")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "foodName": "Oatmeal",
                                  "calories": 350,
                                  "protein": -12.5,
                                  "carbs": -55.0,
                                  "fats": -8.0
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/meal-logs")
                        .header("X-User-Id", "user-123")
                        .contentType(APPLICATION_JSON)
                        .content("{\"foodName\":\"Oatmeal\"}"))
                .andExpect(status().isBadRequest());

        verify(mealLogService, never()).saveLog(any(MealLog.class));
    }
}

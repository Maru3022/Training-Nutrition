package com.example.trainingnutrition.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

@Data
public class MealLogCreateRequest {
    @NotBlank
    private String foodName;

    @NotNull
    @PositiveOrZero
    private Integer calories;

    @NotNull
    @PositiveOrZero
    private Double protein;

    @NotNull
    @PositiveOrZero
    private Double carbs;

    @NotNull
    @PositiveOrZero
    private Double fats;
}

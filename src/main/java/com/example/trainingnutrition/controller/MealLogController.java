package com.example.trainingnutrition.controller;

import com.example.trainingnutrition.domain.jpa.MealLog;
import com.example.trainingnutrition.dto.MealLogCreateRequest;
import com.example.trainingnutrition.service.tracking.MealLogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/meal-logs")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MealLogController {

    private final MealLogService mealLogService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MealLog createMealLog(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody MealLogCreateRequest request) {
        MealLog mealLog = new MealLog();
        mealLog.setFoodName(request.getFoodName());
        mealLog.setCalories(request.getCalories());
        mealLog.setProtein(request.getProtein());
        mealLog.setCarbs(request.getCarbs());
        mealLog.setFats(request.getFats());
        mealLog.setUserId(userId);
        return mealLogService.saveLog(mealLog);
    }

    @GetMapping
    public List<MealLog> getLogsByUserId(@RequestHeader("X-User-Id") String userId) {
        return mealLogService.getLogsByUserId(userId);
    }
}

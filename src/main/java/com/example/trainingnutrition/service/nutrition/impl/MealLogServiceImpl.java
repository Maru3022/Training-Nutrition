package com.example.trainingnutrition.service.nutrition.impl;

import com.example.trainingnutrition.domain.jpa.MealLog;
import com.example.trainingnutrition.repository.jpa.MealLogRepository;
import com.example.trainingnutrition.service.tracking.MealLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MealLogServiceImpl implements MealLogService {
    private final MealLogRepository mealLogRepository;

    @Override
    public MealLog saveLog(
            MealLog mealLog
    ) {
        mealLog.setConsumedAt(LocalDateTime.now());
        return mealLogRepository.save(mealLog);
    }

    @Override
    public List<MealLog> findByUserId(
            String userId
    ) {
        return mealLogRepository.findByUserId(userId);
    }

    @Override
    public List<MealLog> getLogsByUserId(
            String userId
    ){
        return mealLogRepository.findByUserId(userId);
    }
}

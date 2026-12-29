-- Complete the PostgreSQL schema for all Nutrition JPA entities.
-- These tables were previously created implicitly by Hibernate ddl-auto=update.

CREATE TABLE IF NOT EXISTS ingredients (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    calories_per100g INTEGER,
    protein DOUBLE PRECISION,
    fat DOUBLE PRECISION,
    carbohydrates DOUBLE PRECISION,
    unit VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS meal_log (
    id BIGSERIAL PRIMARY KEY,
    food_name VARCHAR(255),
    calories INTEGER,
    protein DOUBLE PRECISION,
    carbs DOUBLE PRECISION,
    fats DOUBLE PRECISION,
    consumed_at TIMESTAMP,
    user_id VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS outbox (
    id BIGSERIAL PRIMARY KEY,
    topic VARCHAR(255),
    event_key VARCHAR(255),
    payload TEXT,
    status VARCHAR(255),
    created_at TIMESTAMP,
    processed_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS dietary_recommendation (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(255),
    goal VARCHAR(255),
    recommended_calories INTEGER,
    protein_grams DOUBLE PRECISION,
    fat_grams DOUBLE PRECISION,
    carbs_grams DOUBLE PRECISION,
    description VARCHAR(1000)
);

CREATE TABLE IF NOT EXISTS nutrition_tips (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255),
    content VARCHAR(255),
    category VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS user_nutrition_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL UNIQUE,
    daily_calories INTEGER,
    protein_g DOUBLE PRECISION,
    fat_g DOUBLE PRECISION,
    carbs_g DOUBLE PRECISION,
    advice VARCHAR(1000),
    created_at TIMESTAMP
);

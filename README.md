<div align="center">

# 🥗 Training Nutrition Service

**Рацион, КБЖУ и персонализированные советы по питанию.**

[FitFlow overview](https://github.com/Maru3022/project-hub) · [GitHub Actions](https://github.com/Maru3022/Training-Nutrition/actions)

![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.4-6DB33F?logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Flyway-4169E1?logo=postgresql)
![Elasticsearch](https://img.shields.io/badge/Elasticsearch-search-005571?logo=elasticsearch)
![Kafka](https://img.shields.io/badge/Kafka-events-231F20?logo=apachekafka)
![Redis](https://img.shields.io/badge/Redis-cache-DC382D?logo=redis)

</div>

---

## 🎯 Назначение

Training Nutrition отвечает за питание пользователя: рассчитывает ориентиры калорий и макронутриентов, хранит записи о приёмах пищи и тренировках, подбирает советы по истории дневника и предоставляет поиск по базе советов.

Сервис также участвует в Saga создания пользователя как шаг **NUTRITION**.

## 🧭 Быстрая навигация

- [Возможности](#-возможности)
- [Архитектура](#-архитектура)
- [API](#-api)
- [Интеграции и данные](#-интеграции-и-данные)
- [Запуск](#-локальный-запуск)
- [Экосистема](#-экосистема-fitflow)

## 🚀 Возможности

| Возможность | Назначение |
|---|---|
| Расчёт КБЖУ | Базовая оценка суточной калорийности и БЖУ по формуле Миффлина — Сан Жеора с учётом активности |
| Дневник питания | Создание и просмотр записей о приёмах пищи |
| Журнал тренировок | Приём записей о тренировочной активности |
| Советы | Подбор рекомендаций на основе записей пользователя |
| Поиск | Полнотекстовый поиск советов через Elasticsearch |
| Saga | Идемпотентная обработка шага NUTRITION и ответ через Outbox |

## 🗺 Архитектура

```mermaid
flowchart LR
    Client[Клиент / Gateway] --> API[Nutrition Service]
    API --> DB[(PostgreSQL)]
    API --> Redis[(Redis)]
    API <--> ES[(Elasticsearch)]
    API <--> Kafka{{Kafka}}
    Saga[Saga Orchestrator] -->|nutrition command| Kafka
    Kafka --> API
    API -->|response via Outbox| Kafka
```

### Потоки данных

- PostgreSQL хранит основные записи и конфигурацию схемы через Flyway.
- Elasticsearch обслуживает поиск по советам; операции создания и удаления поддерживают синхронизацию двух хранилищ на уровне сервиса.
- Redis применяется для кэширования.
- Kafka используется для доменных событий и команд/ответов Saga.

## 🔌 API

Основные endpoints текущей реализации:

| Метод | Endpoint | Назначение / доступ |
|---|---|---|
| GET | `/api/v1/advice` | Персональный совет; требуется `X-User-Id` |
| POST | `/api/v1/training/log` | Записать тренировочную активность; требуется `X-User-Id` |
| POST | `/api/v1/meal-logs` | Добавить приём пищи; требуется `X-User-Id` |
| GET | `/api/v1/meal-logs` | Получить дневник текущего пользователя; требуется `X-User-Id` |
| GET | `/api/v1/tips` | Получить список советов |
| GET | `/api/v1/tips/search?term=` | Поиск советов |
| POST | `/api/v1/tips` | Создать совет; требуется `X-User-Role: ADMIN` |
| POST | `/api/v1/admin/tips` | Admin API: создать совет; требуется `X-User-Role: ADMIN` |
| DELETE | `/api/v1/admin/tips/{id}` | Удалить совет; требуется `X-User-Role: ADMIN` |

Пользовательские маршруты получают идентификатор из заголовка `X-User-Id`; передавайте его через доверенный API Gateway, а не задавайте произвольным значением от клиента.

<details>
<summary><strong>OpenAPI и health</strong></summary>

| Endpoint | Назначение |
|---|---|
| /swagger-ui.html | Swagger UI |
| /api-docs | OpenAPI specification |
| /actuator/health | Health check |

</details>

## 🧩 Интеграции и данные

### Участие в Saga

Nutrition Service получает команду на расчёт питания, обрабатывает её идемпотентно и отправляет результат оркестратору через Transactional Outbox. Повторная доставка сообщения должна быть безопасной.

### Технологический стек

| Слой | Технологии |
|---|---|
| Runtime | Java 21, Spring Boot 4.1.4, Spring Cloud 2025.1.6 |
| Persistence | PostgreSQL, Spring Data JPA, Flyway |
| Search | Elasticsearch |
| Cache | Redis |
| Messaging | Apache Kafka, Spring Kafka |
| Discovery | Netflix Eureka Client |
| API | Spring Web / WebFlux, Bean Validation, springdoc-openapi |
| Tests | JUnit 5, Mockito, Spring Kafka Test, H2 |
| Delivery | Docker, Kubernetes manifests, GitHub Actions |

## ⚡ Локальный запуск

### Требования

- JDK 21+
- PostgreSQL
- Redis
- Elasticsearch
- Kafka
- Eureka Server — если используется регистрация в Service Discovery

### Переменные окружения

```dotenv
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/nutrition_db
SPRING_DATASOURCE_USERNAME=myuser
SPRING_DATASOURCE_PASSWORD=
SPRING_DATA_REDIS_HOST=localhost
SPRING_DATA_REDIS_PORT=6379
SPRING_ELASTICSEARCH_URIS=http://localhost:9200
SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092
EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://localhost:8761/eureka/
```

### Собрать и протестировать

```bash
./mvnw clean verify
```

### Запустить

```bash
./mvnw spring-boot:run
```

Сервис использует порт **8083** по текущей конфигурации документации.

| Компонент | URL |
|---|---|
| API | http://localhost:8083 |
| Swagger UI | http://localhost:8083/swagger-ui.html |
| Health | http://localhost:8083/actuator/health |

## 🔗 Экосистема FitFlow

| Репозиторий | Роль |
|---|---|
| [project-hub](https://github.com/Maru3022/project-hub) | Архитектура платформы |
| [API_Gateway](https://github.com/Maru3022/API_Gateway) | HTTP-маршрутизация |
| [Eureka-server](https://github.com/Maru3022/Eureka-server) | Service discovery |
| [Saga-Orchestrator](https://github.com/Maru3022/Saga-Orchestrator) | Оркестрация регистрации |
| [Training-Servive](https://github.com/Maru3022/Training-Servive) | Тренировки и кабинеты |
| [Trains-Service](https://github.com/Maru3022/Trains-Service) | Прогресс и статистика |
| [Training_Notification](https://github.com/Maru3022/Training_Notification) | Уведомления |
| [Recommendation-Service](https://github.com/Maru3022/Recommendation-Service) | Персональная лента |
| [fitflow-local](https://github.com/Maru3022/fitflow-local) | Локальный запуск всей системы |

---

<p align="center"><sub>Nutrition Service · дневник → расчёты → советы → поиск</sub></p>


## Текущая конфигурация сборки

| Параметр | Версия в текущем `main` |
|---|---|
| Java | 21 |
| Spring Boot | 4.1.4 |
| Spring Cloud | 2025.1.6 |

Источник истины для этих значений — `pom.xml` текущей ветки. Интеграционный runtime FitFlow может закреплять отдельный проверенный commit сервиса в `fitflow-local/runtime-manifest.json`; такой pin не меняет версию default branch этого репозитория.

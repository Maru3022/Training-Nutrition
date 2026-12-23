<div align="center">

# 🥗 Training Nutrition Service

**Питание, дневник рациона и персональные рекомендации FitFlow**

[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.10-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2025.1.5-6DB33F?logo=spring)](https://spring.io/projects/spring-cloud)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Flyway-4169E1?logo=postgresql)](https://www.postgresql.org/)
[![Elasticsearch](https://img.shields.io/badge/Elasticsearch-search-005571?logo=elasticsearch)](https://www.elastic.co/elasticsearch)
[![Kafka](https://img.shields.io/badge/Kafka-events-231F20?logo=apachekafka)](https://kafka.apache.org/)
[![Redis](https://img.shields.io/badge/Redis-cache-DC382D?logo=redis)](https://redis.io/)
[![CI](https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?logo=githubactions)](https://github.com/Maru3022/Training-Nutrition/actions)
[![Security](https://img.shields.io/badge/Security-Trivy%20%2B%20hardening-2E8B57)](https://github.com/Maru3022/Training-Nutrition/actions)

[FitFlow architecture](https://github.com/Maru3022/project-hub) · [Actions](https://github.com/Maru3022/Training-Nutrition/actions) · [Открытый PR](https://github.com/Maru3022/Training-Nutrition/pull/4)

</div>

---

## Навигация

- [Возможности](#-возможности)
- [Архитектура](#-архитектура)
- [Расчёт питания](#-расчёт-питания)
- [API](#-api)
- [Поиск и хранение](#-поиск-и-хранение)
- [Локальная разработка](#-локальная-разработка)
- [Ограничения и безопасность](#-ограничения-и-безопасность)

## 🎯 Возможности

Nutrition Service отвечает за питание пользователя и его дневник:

- Расчёт ориентировочной суточной потребности в энергии и макронутриентах.
- Запись тренировок и приёмов пищи.
- Получение рекомендаций по питанию на основе пользовательских данных и доступного набора советов.
- Хранение советов в PostgreSQL и полнотекстовый поиск через Elasticsearch.
- Участие в Saga создания пользователя и компенсационное удаление созданного профиля.
- Redis-кэширование отдельных результатов.

## 🧭 Архитектура

~~~mermaid
flowchart LR
    Client[Client / Gateway] --> API[Nutrition REST API]
    API --> PG[(PostgreSQL)]
    API --> Redis[(Redis cache)]
    API --> ES[(Elasticsearch)]
    API --> Kafka[(Kafka)]
    Saga[Saga Orchestrator] <--> Kafka
    Kafka --> Consumer[Nutrition saga consumer]
~~~

PostgreSQL — основное реляционное хранилище. Elasticsearch используется для поискового сценария по советам, Redis — для кэширования, Kafka — для событийной интеграции с платформой.

## 🧮 Расчёт питания

В сервисе используется формула Миффлина — Сан Жеора для оценки базального обмена веществ (BMR), после чего учитывается уровень активности. Результат является расчётной оценкой, а не медицинской рекомендацией.

Персональный совет использует данные дневника и бизнес-категории рациона. Логика выбора советов в текущей реализации rule-based: это не модель машинного обучения и не клиническая оценка.

## 🔌 API

| Метод | Endpoint | Назначение |
|---|---|---|
| GET | **/api/v1/advice/{userId}** | Персональный совет |
| POST | **/api/v1/training/log** | Запись тренировочной активности |
| POST | **/api/v1/meal-logs** | Создание записи приёма пищи |
| GET | **/api/v1/meal-logs/{userId}** | Получение дневника питания |
| GET | **/api/v1/tips** | Список советов |
| POST | **/api/v1/tips** | Создание совета |
| GET | **/api/v1/tips/search?term=** | Полнотекстовый поиск |
| POST | **/api/v1/admin/tips** | Административное создание совета |
| DELETE | **/api/v1/admin/tips/{id}** | Удаление совета |

OpenAPI/Swagger доступен через springdoc, если включён в текущем профиле. Типовые пути: **/swagger-ui.html** и **/api-docs**.

## 🔎 Поиск и хранение

Транзакционные данные и список советов хранятся в PostgreSQL. Индекс Elasticsearch используется для быстрого текстового поиска. Операции обновления затрагивают два хранилища, поэтому это не распределённая ACID-транзакция: при сбое между записью в БД и обновлением индекса потребуется восстановительная синхронизация.

Saga-ответ формируется через Outbox-путь, чтобы изменение состояния и запись исходящего события не зависели от успешной отправки в Kafka в той же операции.

## 🚀 Локальная разработка

**Требования:** JDK 21, Maven Wrapper, PostgreSQL, Redis, Elasticsearch и Kafka для соответствующих сценариев.

~~~bash
git clone https://github.com/Maru3022/Training-Nutrition.git
cd Training-Nutrition

# Сборка и тесты
./mvnw clean verify

# Запуск приложения
./mvnw spring-boot:run
~~~

Стандартный порт приложения в конфигурации — **8083**.

<details>
<summary><strong>Пример локальных адресов зависимостей</strong></summary>

~~~dotenv
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/nutrition_db
SPRING_DATASOURCE_USERNAME=local_user
SPRING_DATASOURCE_PASSWORD=replace-locally
SPRING_DATA_REDIS_HOST=localhost
SPRING_DATA_REDIS_PORT=6379
SPRING_ELASTICSEARCH_URIS=http://localhost:9200
SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092
EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://localhost:8761/eureka/
~~~

Это ориентир для local-профиля. Фактические ключи и значения по умолчанию берите из конфигурации активной ветки.

</details>

## 🔐 Ограничения и безопасность

- Расчёты КБЖУ — ориентировочные программные оценки, а не замена консультации специалиста.
- Elasticsearch и PostgreSQL не участвуют в общей распределённой транзакции; учитывайте возможность временного расхождения индекса.
- Не коммитьте пароли, ключи и приватные endpoint URLs.
- Для production-like запуска используйте отдельные секреты и ограниченный доступ к административным endpoints.

## 🔗 Связанные компоненты

- [Saga Orchestrator](https://github.com/Maru3022/Saga-Orchestrator)
- [Training Service](https://github.com/Maru3022/Training-Servive)
- [Trains Service](https://github.com/Maru3022/Trains-Service)
- [Notification Service](https://github.com/Maru3022/Training_Notification)
- [Eureka Server](https://github.com/Maru3022/Eureka-server)

---

<sub>FitFlow Nutrition Service · PostgreSQL · Elasticsearch · Redis · Kafka</sub>

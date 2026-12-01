# TaskTracker

TaskTracker — REST API-приложение для управления задачами. Позволяет создавать задачи, отслеживать их выполнение, изменять приоритеты и статусы, а также управлять списком задач.

Проект построен на Spring Boot с использованием PostgreSQL и предоставляет HTTP API для взаимодействия с клиентскими приложениями.

## Возможности

- Создание задач с указанием названия, описания и приоритета.
- Просмотр отдельной задачи и списка задач.
- Редактирование существующих задач.
- Изменение статуса задачи с учётом допустимых переходов.
- Отмена и завершение задач.
- Удаление задач с проверкой текущего статуса.
- Поиск задач по названию.
- Фильтрация по статусу и приоритету.
- Получение статистики по задачам.
- Валидация входных данных.
- Обработка ошибок с использованием `ProblemDetail`.
- Сохранение истории изменения статусов задач.

## Технологический стек

| Категория | Технологии |
|---|---|
| Язык | Java 21 |
| Framework | Spring Boot |
| Web | Spring Web |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL |
| Database migrations | Flyway |
| Validation | Jakarta Bean Validation |
| Testing | JUnit 5, Mockito, MockMvc |
| Integration testing | Testcontainers |
| Build | Maven |
| Containerization | Docker, Docker Compose |
| API documentation | Springdoc OpenAPI / Swagger UI |
| CI | GitHub Actions |

## Модель задачи

Каждая задача содержит следующие основные поля:

| Поле | Описание |
|---|---|
| `id` | Уникальный идентификатор |
| `title` | Название задачи |
| `description` | Описание |
| `status` | Текущий статус |
| `priority` | Приоритет |
| `createdAt` | Дата создания |
| `updatedAt` | Дата последнего обновления |
| `completedAt` | Дата завершения |

### Статусы

| Статус | Описание |
|---|---|
| `NEW` | Новая задача |
| `IN_PROGRESS` | Задача находится в работе |
| `DONE` | Задача завершена |
| `CANCELLED` | Задача отменена |

Допустимые переходы между статусами:

```text
NEW ────────────> IN_PROGRESS ────────────> DONE
 │                      │
 │                      └─────────────────> CANCELLED
 │
 └───────────────────────────────────────> CANCELLED
```

Задачи в статусе `DONE` и `CANCELLED` являются терминальными: дальнейшее изменение их статуса не допускается.

Удаление разрешено для задач в статусах `NEW`, `DONE` и `CANCELLED`. Задачи со статусом `IN_PROGRESS` удалять нельзя.

### Приоритеты

- `LOW`
- `MEDIUM`
- `HIGH`
- `CRITICAL`

## REST API

Базовый путь API:

```text
/api/v1/tasks
```

Основные endpoints:

| HTTP method | Endpoint | Описание |
|---|---|---|
| `POST` | `/api/v1/tasks` | Создание задачи |
| `GET` | `/api/v1/tasks` | Получение списка задач |
| `GET` | `/api/v1/tasks/{id}` | Получение задачи по ID |
| `PUT` | `/api/v1/tasks/{id}` | Обновление задачи |
| `PATCH` | `/api/v1/tasks/{id}/status` | Изменение статуса |
| `DELETE` | `/api/v1/tasks/{id}` | Удаление задачи |

Дополнительные параметры поиска, фильтрации и статистики можно посмотреть в контроллерах проекта и документации Swagger.

## Требования

Для локального запуска без Docker:

- Java 21
- Maven
- PostgreSQL

Для запуска через Docker Compose:

- Docker
- Docker Compose

## Настройка

Перед запуском необходимо настроить подключение к PostgreSQL.

Параметры подключения задаются через переменные окружения:

```properties
DB_HOST=localhost
DB_PORT=5432
DB_NAME=tasktracker
DB_USERNAME=postgres
DB_PASSWORD=postgres
```

Конкретные значения и названия переменных должны соответствовать конфигурации `../../../Desktop/application.yaml`.

## Запуск

### Вариант 1. Docker Compose

Запусти контейнеры:

```bash
docker compose up -d
```

Остановка:

```bash
docker compose down
```

Для остановки с удалением данных PostgreSQL:

```bash
docker compose down -v
```

### Вариант 2. Локальный запуск

1. Запусти PostgreSQL.
2. Создай базу данных `tasktracker`.
3. Настрой параметры подключения в `../../../Desktop/application.yaml` или через переменные окружения.
4. Запусти приложение:

```bash
./mvnw spring-boot:run
```

В Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

По умолчанию приложение доступно по адресу:

```text
http://localhost:8888
```

Миграции базы данных выполняются автоматически с помощью Flyway при запуске приложения.

## Swagger UI

После запуска приложения документация API доступна по адресу:

```text
http://localhost:8888/swagger-ui/index.html
```

Swagger UI позволяет просматривать endpoints и отправлять HTTP-запросы непосредственно из браузера.

## Тестирование

Запуск тестов:

```bash
./mvnw test
```

Полная проверка проекта:

```bash
./mvnw clean verify
```

Для интеграционных тестов используется Testcontainers, который поднимает PostgreSQL в Docker-контейнере.

## Структура проекта

```text
src/
├── main/
│   ├── java/
│   │   └── org/nurfet/tasktracker/
│   │       ├── config/
│   │       ├── controller/
│   │       ├── domain/
│   │       │   ├── entity/
│   │       │   └── enums/
│   │       ├── dto/
│   │       ├── exception/
│   │       ├── mapper/
│   │       ├── repository/
│   │       └── service/
│   └── resources/
│       ├── db/migration/
│       └── application.yaml/
└── test/
    └── java/
```

Структура приведена в обобщённом виде и может отличаться от фактической организации пакетов.
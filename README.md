# TaskTracker

TaskTracker — full-stack приложение для управления задачами. Позволяет создавать задачи, отслеживать их выполнение, изменять приоритеты и статусы, а также управлять списком задач.

Проект состоит из REST API на Spring Boot и клиентского приложения на React. Backend отвечает за бизнес-логику, взаимодействие с PostgreSQL и обработку запросов, а frontend предоставляет пользовательский интерфейс для работы с задачами.

## Возможности

### Управление задачами

- Создание задач с указанием названия, описания и приоритета.
- Просмотр отдельной задачи и списка задач.
- Редактирование существующих задач.
- Изменение статуса задачи с учётом допустимых переходов.
- Отмена и завершение задач.
- Удаление задач с проверкой текущего статуса.
- Поиск задач по названию.
- Фильтрация по статусу и приоритету.
- Валидация входных данных.
- Обработка ошибок с использованием `ProblemDetail`.

### Frontend

- Просмотр списка задач.
- Создание и редактирование задач.
- Изменение статусов и приоритетов.
- Поиск и фильтрация задач.
- Взаимодействие с backend через REST API.

## Технологический стек

| Категория | Технологии |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot |
| Web | Spring Web |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL |
| Database migrations | Flyway |
| Validation | Jakarta Bean Validation |
| Testing | JUnit 5, Mockito, MockMvc |
| Integration testing | Testcontainers |
| Build | Maven |
| Frontend | React 19, TypeScript |
| Frontend build tool | Vite |
| Styling | Tailwind CSS 4 |
| Data fetching | TanStack Query |
| Routing | React Router |
| Schema validation | Zod |
| Web server | Nginx |
| Containerization | Docker, Docker Compose |
| API documentation | Springdoc OpenAPI / Swagger UI |
| CI | GitHub Actions |

## Архитектура

Приложение состоит из трёх основных компонентов:

- **Frontend** — React-приложение, предоставляющее пользовательский интерфейс.
- **Backend** — Spring Boot REST API, реализующее бизнес-логику и взаимодействие с базой данных.
- **Database** — PostgreSQL для хранения задач и связанных данных.

Frontend взаимодействует с backend через HTTP-запросы. Backend обрабатывает запросы и выполняет операции с PostgreSQL.

Nginx используется для раздачи собранного frontend-приложения и проксирования API-запросов.

## Модель задачи

Каждая задача содержит следующие основные поля:

| Поле | Описание |
|---|---|
| `id` | Уникальный идентификатор |
| `title` | Название |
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

Задачи в статусах `DONE` и `CANCELLED` являются терминальными: дальнейшее изменение их статуса не допускается.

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

Дополнительные параметры поиска, фильтрации и статистики доступны в реализации API и документации Swagger.

## Frontend

Клиентское приложение разработано с использованием React и TypeScript.

Frontend предоставляет графический интерфейс для управления задачами и взаимодействует с backend через REST API.

Для запуска через Docker Compose frontend доступен по адресу:

```text
http://localhost:3000
```

Порт можно изменить с помощью переменной `FRONTEND_PORT` в файле `.env`.

## Требования

Для запуска через Docker Compose:

- Docker
- Docker Compose

Для локального запуска backend:

- Java 21
- Maven
- PostgreSQL

Для локального запуска frontend:

- Node.js
- npm

## Настройка

Перед запуском через Docker Compose создай файл `.env` в корне проекта на основе `.env.example`:

```bash
cp .env.example .env
```

В Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

При необходимости измени значения переменных:

```dotenv
POSTGRES_VERSION=18
POSTGRES_USER=postgres
POSTGRES_PASSWORD=change_me
POSTGRES_DB=tasktrackerdb

FRONTEND_PORT=3000
DB_PORT=5432

# RESTART_POLICY=unless-stopped
# SWAGGER_ENABLED=true
```

| Переменная | Назначение |
|---|---|
| `POSTGRES_VERSION` | Версия образа PostgreSQL |
| `POSTGRES_USER` | Пользователь PostgreSQL |
| `POSTGRES_PASSWORD` | Пароль PostgreSQL |
| `POSTGRES_DB` | Имя базы данных |
| `FRONTEND_PORT` | Порт frontend на хосте |
| `DB_PORT` | Порт PostgreSQL на хосте |
| `RESTART_POLICY` | Политика перезапуска контейнеров |
| `SWAGGER_ENABLED` | Включение или отключение Swagger UI и OpenAPI |

По умолчанию Swagger UI и OpenAPI отключены. Для локальной проверки их можно включить, добавив `SWAGGER_ENABLED=true` в `.env`.

Файл `.env` содержит настройки окружения и конфиденциальные данные. Не добавляй его в Git. Для репозитория используется `.env.example` с демонстрационными значениями.

## Запуск

### Вариант 1. Docker Compose

Запуск всех сервисов с предварительной сборкой образов:

```bash
docker compose up --build -d
```

Docker Compose собирает frontend и backend, запускает PostgreSQL и обеспечивает порядок запуска сервисов с учётом проверок готовности.

После запуска приложение доступно по следующим адресам:

| Сервис | Адрес |
|---|---|
| Frontend | http://localhost:3000 |
| Backend API | http://localhost:8888/api/v1 |
| Swagger UI | http://localhost:8888/swagger-ui.html |
| Actuator Health | http://localhost:8888/actuator/health |

Остановка контейнеров:

```bash
docker compose down
```

Остановка с удалением данных PostgreSQL:

```bash
docker compose down -v
```

**Внимание:** команда `docker compose down -v` удаляет Docker volumes, в том числе данные PostgreSQL.

### Вариант 2. Локальный запуск backend

1. Запусти PostgreSQL.
2. Создай базу данных `tasktrackerdb`.
3. Установи необходимые переменные окружения:

```text
DB_URL=jdbc:postgresql://localhost:5432/tasktrackerdb
POSTGRES_USER=postgres
POSTGRES_PASSWORD=your_password
```

4. Запусти backend:

Linux / macOS:

```bash
./mvnw spring-boot:run
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

По умолчанию backend запускается на порту `8888`.

Миграции базы данных выполняются автоматически с помощью Flyway при запуске приложения.

### Локальный запуск frontend

1. Перейди в директорию frontend:

```bash
cd tasktracker-frontend
```

2. Установи зависимости:

```bash
npm ci
```

3. Запусти dev-сервер:

```bash
npm run dev
```

Для локальной разработки frontend должен быть настроен на обращение к backend по адресу `http://localhost:8888`.

## Swagger UI

Документация REST API доступна по адресу:

```text
http://localhost:8888/swagger-ui.html
```

Swagger UI позволяет просматривать endpoints, изучать параметры запросов и отправлять HTTP-запросы непосредственно из браузера.

## Тестирование

Запуск тестов:

```bash
./mvnw test
```

Полная проверка проекта:

```bash
./mvnw clean verify
```

Для интеграционных тестов используется Testcontainers, который запускает PostgreSQL в Docker-контейнере.

## Структура проекта

```text
TaskTracker/
├── docker/
│   ├── backend/
│   │   └── Dockerfile
│   └── frontend/
│       ├── Dockerfile
│       ├── nginx.conf
│       └── default.conf
│
├── tasktracker-frontend/
│   ├── public/
│   ├── src/
│   ├── package.json
│   ├── package-lock.json
│   └── vite.config.ts
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── org/nurfet/tasktracker/
│   │   │       ├── config/
│   │   │       ├── controller/
│   │   │       ├── domain/
│   │   │       │   ├── entity/
│   │   │       │   └── enums/
│   │   │       ├── dto/
│   │   │       ├── exception/
│   │   │       ├── mapper/
│   │   │       ├── repository/
│   │   │       └── service/
│   │   └── resources/
│   │       ├── db/
│   │       │   ├── migration/
│   │       │   └── dev/
│   │       ├── application.yaml
│   │       ├── application-dev.yaml
│   │       └── application-prod.yaml
│   └── test/
│       └── java/
│
├── .dockerignore
├── .env.example
├── .gitignore
├── compose.yaml
├── pom.xml
└── README.md
```
# TaskTracker

TaskTracker — full-stack приложение для управления задачами. Позволяет создавать задачи, отслеживать их выполнение, изменять приоритеты и статусы, а также управлять списком задач.

Проект состоит из REST API на Spring Boot и клиентского приложения на React. Backend отвечает за бизнес-логику, взаимодействие с PostgreSQL и обработку запросов, а frontend предоставляет пользовательский интерфейс для работы с задачами.

## Возможности

### Управление задачами

- Создание задач с указанием названия, описания и приоритета.
- Просмотр отдельной задачи и списка задач (с постраничностью и сортировкой).
- Редактирование задач, находящихся в статусах `NEW` и `IN_PROGRESS`. Задачи в терминальных статусах (`DONE`, `CANCELLED`) редактировать нельзя.
- Изменение статуса задачи с учётом допустимых переходов.
- Завершение и отмена задач.
- Удаление задач с проверкой текущего статуса.
- Поиск задач по названию.
- Фильтрация по статусу, приоритету и активности (активные / завершённые).
- Валидация входных данных.
- Обработка ошибок с использованием `ProblemDetail`.

### Frontend

- Просмотр списка задач и карточки отдельной задачи.
- Создание и редактирование задач.
- Изменение статусов (взять в работу, завершить, отменить) и удаление задач.
- Поиск и фильтрация задач, постраничная навигация.
- Взаимодействие с backend через REST API.

## Технологический стек

| Категория | Технологии |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot |
| Web | Spring Web MVC |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL |
| Database migrations | Flyway |
| Validation | Jakarta Bean Validation |
| Mapping | MapStruct |
| Testing | JUnit 5, MockMvc |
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
- **Database** — PostgreSQL для хранения задач.

Frontend взаимодействует с backend через HTTP-запросы. Backend обрабатывает запросы и выполняет операции с PostgreSQL.

В Docker Compose Nginx раздаёт собранное frontend-приложение и проксирует запросы `/api/*` на backend.

Backend имеет три профиля Spring:

- `dev` — для локальной разработки: подробное логирование SQL, Swagger UI включён, Flyway дополнительно применяет демо-данные из `db/dev/R__data.sql`.
- `prod` — для эксплуатации: минимальное логирование, Swagger UI отключён, `ddl-auto: validate`.
- `test` — используется интеграционными тестами.

## Модель задачи

Каждая задача содержит следующие поля:

| Поле | Описание |
|---|---|
| `id` | Уникальный идентификатор |
| `title` | Название (обязательное, до 200 символов) |
| `description` | Описание (до 2000 символов) |
| `status` | Текущий статус |
| `priority` | Приоритет |
| `createdAt` | Дата создания |
| `updatedAt` | Дата последнего обновления |
| `completedAt` | Дата завершения (заполняется при переходе в `DONE`) |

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

Задачи в статусах `DONE` и `CANCELLED` являются терминальными: дальнейшее изменение их статуса и редактирование не допускается.

Удаление разрешено для задач в статусах `NEW`, `DONE` и `CANCELLED`. Задачи со статусом `IN_PROGRESS` удалять нельзя.

### Приоритеты

- `LOW`
- `MEDIUM` (по умолчанию)
- `HIGH`
- `CRITICAL`

## REST API

Базовый путь API:

```text
/api/v1/tasks
```

Endpoints:

| HTTP method | Endpoint | Описание |
|---|---|---|
| `POST` | `/api/v1/tasks` | Создание задачи |
| `GET` | `/api/v1/tasks` | Получение списка задач (постранично) |
| `GET` | `/api/v1/tasks/{id}` | Получение задачи по ID |
| `PUT` | `/api/v1/tasks/{id}` | Обновление задачи (только для `NEW` и `IN_PROGRESS`) |
| `PATCH` | `/api/v1/tasks/{id}/status` | Изменение статуса (тело `{ "newStatus": "..." }`) |
| `DELETE` | `/api/v1/tasks/{id}` | Удаление задачи |

Параметры списка задач (`GET /api/v1/tasks`):

| Параметр | Описание |
|---|---|
| `status` | Фильтр по статусу |
| `priority` | Фильтр по приоритету |
| `active` | `true` — только активные (`NEW`, `IN_PROGRESS`), `false` — только терминальные |
| `q` | Поиск по названию (без учёта регистра, до 200 символов) |
| `page`, `size` | Постраничность (по умолчанию `size=20`) |
| `sort` | Сортировка; допустимые поля: `id`, `title`, `status`, `priority`, `createdAt`, `updatedAt`, `completedAt` (по умолчанию `createdAt,id` по убыванию) |

Полное описание API доступно в Swagger UI (см. раздел «Swagger UI»).

## Frontend

Клиентское приложение разработано с использованием React и TypeScript. Маршруты: `/tasks` (список) и `/tasks/:id` (карточка задачи).

Для запуска через Docker Compose frontend доступен по адресу:

```text
http://localhost:3000
```

Порт можно изменить с помощью переменной `FRONTEND_PORT` в файле `.env`.

## Требования

Для запуска через Docker Compose:

- Docker
- Docker Compose

Для локального запуска backend в dev-режиме (с Testcontainers):

- Java 21
- Docker (для контейнера PostgreSQL)

Для локального запуска backend без Testcontainers (например, по профилю `prod`):

- Java 21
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

# RESTART_POLICY=unless-stopped
# SWAGGER_ENABLED=true
```

| Переменная | Назначение |
|---|---|
| `POSTGRES_VERSION` | Версия образа PostgreSQL (по умолчанию `18`) |
| `POSTGRES_USER` | Пользователь PostgreSQL |
| `POSTGRES_PASSWORD` | Пароль PostgreSQL (обязательная, без значения по умолчанию) |
| `POSTGRES_DB` | Имя базы данных |
| `FRONTEND_PORT` | Порт frontend на хосте |
| `RESTART_POLICY` | Политика перезапуска контейнеров (по умолчанию `no`) |
| `SWAGGER_ENABLED` | Включение или отключение Swagger UI и OpenAPI в Docker Compose |

Порт PostgreSQL в Docker Compose на хост не публикуется — база доступна только backend-контейнеру.

По умолчанию Swagger UI и OpenAPI в Docker Compose отключены. Для локальной проверки их можно включить, добавив `SWAGGER_ENABLED=true` в `.env`.

Файл `.env` содержит настройки окружения и конфиденциальные данные. Не добавляй его в Git. Для репозитория используется `.env.example` с демонстрационными значениями.

## Запуск

### Вариант 1. Docker Compose

Запуск всех сервисов с предварительной сборкой образов:

```bash
docker compose up --build -d
```

Docker Compose собирает frontend и backend, запускает PostgreSQL и обеспечивает порядок запуска сервисов с учётом проверок готовности. Backend запускается с профилем `dev`.

После запуска приложение доступно по следующим адресам:

| Сервис | Адрес |
|---|---|
| Frontend | http://localhost:3000 |
| Backend API | http://localhost:8888/api/v1 |
| Actuator Health | http://localhost:8888/actuator/health |
| Swagger UI | http://localhost:8888/swagger-ui.html — только при `SWAGGER_ENABLED=true` |

Остановка контейнеров:

```bash
docker compose down
```

Остановка с удалением данных PostgreSQL:

```bash
docker compose down -v
```

**Внимание:** команда `docker compose down -v` удаляет Docker volumes, в том числе данные PostgreSQL.

### Вариант 2. Локальный запуск backend (Testcontainers)

Для локальной разработки предусмотрена точка входа `org.nurfet.config.TestTaskTrackerApplication` в тестовых исходниках. Она запускает приложение с профилем `dev`, а PostgreSQL поднимает в Docker-контейнере (`postgres:18`) через Testcontainers. Настраивать базу и переменные окружения не нужно: подключение к контейнеру подставляется через `@ServiceConnection`.

В IntelliJ IDEA запусти конфигурацию `TestTaskTrackerApplication`. Из командной строки:

```bash
./mvnw spring-boot:test-run
```

В Windows:

```powershell
.\mvnw.cmd spring-boot:test-run
```

Особенности режима:

- Данные хранятся во временном контейнере и уничтожаются при остановке приложения (в логе выводится соответствующее предупреждение).
- Flyway применяет миграции и демо-данные из `db/dev/R__data.sql`.
- Swagger UI доступен по адресу `http://localhost:8888/swagger-ui.html`.

По умолчанию backend запускается на порту `8888`.

### Вариант 3. Локальный запуск backend с внешним PostgreSQL

Если нужна постоянная база данных:

1. Запусти PostgreSQL.
2. Создай базу данных `tasktrackerdb`.
3. Установи переменные окружения:

```text
DB_URL=jdbc:postgresql://localhost:5432/tasktrackerdb
POSTGRES_USER=postgres
POSTGRES_PASSWORD=your_password
SPRING_PROFILES_ACTIVE=prod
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

Миграции базы данных выполняются автоматически с помощью Flyway при запуске приложения. В профиле `prod` Swagger UI отключён.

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

Dev-сервер доступен по адресу `http://localhost:5173` и проксирует запросы `/api/*` на backend. Адрес backend задаётся переменной `VITE_BACKEND_URL` (по умолчанию `http://localhost:8888`), см. `tasktracker-frontend/.env.example`.

## Swagger UI

Swagger UI включён в профиле `dev` (в том числе в Testcontainers-режиме и в Docker Compose с `SWAGGER_ENABLED=true`) и отключён в профиле `prod`.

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

Testcontainers используется в двух режимах:

- **Интеграционные тесты** — поднимают PostgreSQL в Docker-контейнере (`ContainersConfig`).
- **Локальный запуск backend** — точка входа `TestTaskTrackerApplication` (см. «Вариант 2»).

Основные тестовые классы:

- `TaskStatusTest` — допустимые переходы статусов.
- `GlobalExceptionHandlerTest` — обработка ошибок (MockMvc standalone).
- `ServiceIntegrationTest` — сервисный слой с реальной PostgreSQL.
- `TaskControllerIntegrationTest` — REST API через HTTP-клиент.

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
│   ├── src/
│   │   ├── app/            # провайдеры и роутер
│   │   ├── components/     # layout и UI-компоненты
│   │   ├── features/tasks/ # api, хуки, схемы, компоненты задач
│   │   ├── lib/            # api-client, форматирование
│   │   └── pages/          # TasksPage, TaskDetailsPage
│   ├── .env.example
│   ├── index.html
│   ├── package.json
│   ├── package-lock.json
│   ├── tsconfig.json
│   └── vite.config.ts
│
├── src/
│   ├── main/
│   │   ├── java/org/nurfet/tasktracker/
│   │   │   ├── controller/
│   │   │   ├── domain/
│   │   │   │   ├── entity/   # Task, ClockConfig, JpaConfig
│   │   │   │   └── enums/    # TaskStatus, TaskPriority
│   │   │   ├── dto/
│   │   │   │   ├── request/
│   │   │   │   └── response/
│   │   │   ├── exception/
│   │   │   ├── mapper/
│   │   │   ├── repository/
│   │   │   │   └── spec/     # TaskFilter, TaskSpecifications
│   │   │   ├── service/
│   │   │   ├── util/
│   │   │   └── TaskTrackerApplication.java
│   │   └── resources/
│   │       ├── db/
│   │       │   ├── migration/  # V1__create_tables.sql
│   │       │   └── dev/        # R__data.sql (демо-данные)
│   │       ├── application.yaml
│   │       ├── application-dev.yaml
│   │       └── application-prod.yaml
│   └── test/
│       ├── java/org/nurfet/
│       │   ├── config/       # TestTaskTrackerApplication, ContainersConfig, ...
│       │   └── tasktracker/  # тесты
│       └── resources/
│           └── application-test.yaml
│
├── .dockerignore
├── .env.example
├── .gitignore
├── compose.yaml
├── pom.xml
└── README.md
```

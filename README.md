# FitAI Backend

Kotlin/Spring Boot API для FitAI. Требуется Java 21, PostgreSQL и Logto.

## Локальный запуск

PostgreSQL и Logto можно поднять через соседний Python-проект. Для этого сервиса нужна отдельная база `fitai_backend`:

```bash
docker compose -f ../backend/compose.yaml up -d postgres logto
docker compose -f ../backend/compose.yaml exec -T postgres createdb -U fitness fitai_backend
./gradlew bootRun
```

`createdb` выполняется один раз. При запуске Flyway создаёт таблицу `users` в `fitai_backend`.

Настройки через переменные окружения:

| Переменная | Значение по умолчанию |
| --- | --- |
| `FITAI_DB_URL` | `jdbc:postgresql://localhost:5432/fitai_backend` |
| `FITAI_DB_USER` | `fitness` |
| `FITAI_DB_PASSWORD` | `fitness_local` |
| `LOGTO_ISSUER` | `http://localhost:3001/oidc` |
| `LOGTO_AUDIENCE` | `https://api.fitness.local` |
| `MCP_RESOURCE_URL` | `http://localhost:8000/mcp` |
| `HTTP_PORT` | `8000` |

## Интерфейсы

- `GET /api/v1/me` — профиль пользователя из `sub` токена Logto; до онбординга возвращает `404`.
- `PUT /api/v1/me` — сохраняет профиль. Пример тела: `{"gender":"female","weight_kg":65,"max_push_ups":18,"bench_press_kg":45,"squat_kg":70}`. Силовые показатели можно опустить.
- `/mcp` — инструменты `get_profile` и `save_profile`. Для MCP нужен токен Logto с audience, равным `MCP_RESOURCE_URL`.
- `/swagger-ui.html` — интерактивное описание HTTP API. Для вызова `/me` укажите Bearer токен Logto.

Проверка: `./gradlew test`.

# FitAI Backend

Kotlin/Spring Boot API для FitAI. Требуется Java 21, PostgreSQL и Logto.

## Локальный запуск

PostgreSQL и Logto запускаются через Compose в корне проекта. Для этого сервиса нужна отдельная база `fitai_backend`:

```bash
docker compose up -d postgres logto
docker compose exec -T postgres createdb -U fitness fitai_backend
./gradlew bootRun
```

`createdb` выполняется один раз. Compose использует существующий проект и тома `fitness`, поэтому ранее созданные данные сохраняются. При первом создании тома автоматически создаётся база Logto; Flyway создаёт таблицы приложения в `fitai_backend`.

В Logto настройте API resource `http://127.0.0.1:8000` и MCP resource `http://127.0.0.1:8000/mcp`; audience должен совпадать с настройкой приложения. После смены issuer или адресов ресурсов обновите настройки клиентов Logto и получите новые токены.

Настройки через переменные окружения:

| Переменная | Значение по умолчанию |
| --- | --- |
| `FITAI_DB_URL` | `jdbc:postgresql://127.0.0.1:5432/fitai_backend` |
| `FITAI_DB_USER` | `fitness` |
| `FITAI_DB_PASSWORD` | `fitness_local` |
| `LOGTO_ISSUER` | `http://127.0.0.1:3001/oidc` |
| `LOGTO_AUDIENCE` | `http://127.0.0.1:8000` |
| `MCP_RESOURCE_URL` | `http://127.0.0.1:8000/mcp` |
| `HTTP_PORT` | `8000` |

### Подключённые агенты

`GET /api/v1/me/agents` возвращает историю MCP-клиентов текущего пользователя из PostgreSQL. Первый авторизованный `POST /mcp`, включая `tools/list`, добавляет клиента. Следующие обращения обновляют `last_seen_at`. До первого обращения список пуст. После отзыва доступа история сохраняется. Учёт активности начинается с миграции V12.

Названия провайдеров задаются переменными `FITAI_CHATGPT_CLIENT_IDS`, `FITAI_CLAUDE_CLIENT_IDS`, `FITAI_GEMINI_CLIENT_IDS`, `FITAI_GROK_CLIENT_IDS` и `FITAI_CURSOR_CLIENT_IDS`. Каждая принимает список точных OAuth client ID через запятую. Указывайте каждый ID один раз. Для клиентов Grok и Cursor API возвращает `provider: "grok"` и сохраняет исходный `client_id`. Остальные клиенты получают значение `other`. Формат ответа и поведение экранов описаны в [мобильной спецификации](docs/mobile-agent-connection-spec.md).

Проверка: `./gradlew test`.

## Запуск в Dokploy

В реестр `images.mindoo.ru` опубликована версия образа с тегом `0.1.0`.

В репозитории есть многоэтапный `Dockerfile`: Dokploy собирает JAR из исходников, а запускает его в образе с Java 21. PostgreSQL и Logto разворачиваются отдельно. При первом запуске Flyway применит миграции к указанной базе; пользователь базы должен иметь права на создание и изменение таблиц.

1. Создайте приложение в Dokploy, подключите репозиторий и выберите тип сборки **Dockerfile**. Путь к Dockerfile — `Dockerfile`, контекст сборки — корень репозитория.
2. В настройках переменных окружения приложения задайте значения для сервера:

   ```dotenv
   FITAI_DB_URL=jdbc:postgresql://<postgres-host>:5432/fitai_backend
   FITAI_DB_USER=<postgres-user>
   FITAI_DB_PASSWORD=<postgres-password>
   LOGTO_ISSUER=https://<logto-domain>/oidc
   LOGTO_AUDIENCE=<api-resource-identifier>
   MCP_RESOURCE_URL=https://<api-domain>/mcp
   HTTP_PORT=8000
   ```

   Используйте адрес PostgreSQL, доступный контейнеру приложения, и существующую базу `fitai_backend`. В контейнере `localhost` указывает на сам контейнер, а не на сервер или отдельный контейнер базы. `LOGTO_ISSUER` должен совпадать с issuer токенов и быть доступным приложению для загрузки ключей; `LOGTO_AUDIENCE` и `MCP_RESOURCE_URL` должны совпадать с соответствующими audience токенов Logto. Пароль задавайте в Dokploy, не сохраняйте в репозитории.
3. Настройте домен и проксирование на порт контейнера `8000`, затем запустите развёртывание. Если меняете `HTTP_PORT`, укажите тот же внутренний порт в настройках домена Dokploy.
4. Проверьте `https://<api-domain>/actuator/health`. Значение `UP` означает, что приложение и проверяемые зависимости доступны.

Базовые образы JDK и JRE зафиксированы по digest в `Dockerfile`; для обновления Java или базовой системы их нужно обновить вручную.

Для сборки используется Docker BuildKit: дистрибутив Gradle и зависимости сохраняются в кеше сборщика между запусками `push.sh`. После очистки кеша Docker или смены сборщика они скачаются повторно.

Для локальной проверки образа:

```bash
docker build -t fitai-backend .
docker run --rm -p 8000:8000 --env-file .env fitai-backend
```

Создайте `.env` локально по примеру выше, заменив значения на доступные из контейнера. Файл `.env` не попадает в контекст сборки и не должен содержаться в Git.

**Перед публикацией:** сейчас `POST /api/v1/admin/catalog/import` доступен без авторизации. Ограничьте доступ к нему на уровне прокси или сети, если сервер доступен извне.

## Правила архитектуры

Код разделён на входные адаптеры, прикладные обработчики, домен, порты и выходные адаптеры. Стрелки на диаграммах ниже показывают **вызовы во время выполнения**. Зависимости в коде направлены внутрь: контроллер зависит от обработчика, обработчик — от домена и портов, адаптер хранения реализует порт. Домен не зависит от Spring, контроллеров или хранения.

### Команда: изменение состояния

```mermaid
sequenceDiagram
    actor Client as Клиент
    participant Controller as Контроллер / MCP-адаптер
    participant Handler as CommandHandler
    participant Port as Порт репозитория
    participant Adapter as Адаптер хранения
    participant DB as База данных
    participant Aggregate as Агрегат

    Client->>Controller: Запрос
    Controller->>Handler: Command из входного DTO
    Note over Handler: Транзакция охватывает весь handle()
    Handler->>Port: Загрузить состояние, если нужно
    Port->>Adapter: Вызов реализации
    Adapter->>DB: Чтение
    DB-->>Adapter: Данные
    Adapter-->>Handler: Агрегат
    Handler->>Aggregate: Доменная операция
    Aggregate-->>Handler: Новое состояние / ошибка
    Handler->>Port: Сохранить изменения
    Port->>Adapter: Вызов реализации
    Adapter->>DB: Запись
    DB-->>Adapter: Результат
    Adapter-->>Handler: Результат
    Handler-->>Controller: Результат команды
    Controller-->>Client: Внешний ответ
```

`CommandHandler` координирует доменные операции и работу через порты. Он задаёт транзакционную границу: если команда сохраняет несколько агрегатов, все записи входят в одну транзакцию. Агрегат защищает свои инварианты; контроллер переводит доменные ошибки во внешний формат. Аннотации Spring для регистрации обработчика и транзакции допустимы в прикладном слое, бизнес-правила остаются в домене.

### Запрос: чтение данных

```mermaid
sequenceDiagram
    actor Client as Клиент
    participant Controller as Контроллер / MCP-адаптер
    participant Handler as QueryHandler
    participant Port as Порт чтения
    participant Adapter as Адаптер чтения
    participant DB as Источник данных

    Client->>Controller: Запрос
    Controller->>Handler: Query из входных параметров
    Note over Handler: При необходимости read-only транзакция
    Handler->>Port: Получить данные
    Port->>Adapter: Вызов реализации
    Adapter->>DB: Чтение
    DB-->>Adapter: Данные
    Adapter-->>Handler: Результат чтения
    Handler-->>Controller: Прикладной DTO
    Controller-->>Client: Внешний ответ
```

`QueryHandler` не изменяет состояние. Для чтения можно использовать отдельную модель, если загрузка агрегата не нужна. Внешний формат ответа задаёт входной адаптер; прикладной DTO не содержит типов базы данных или HTTP.

### Границы

- Контроллер и MCP-адаптер вызывают обработчики, но не JPA-репозитории и не внешние сервисы напрямую.
- Обработчики зависят от интерфейсов портов. Конкретные адаптеры подставляются конфигурацией приложения.
- Адаптер хранения переводит между моделью хранения и доменными объектами либо прикладными DTO. Модель хранения не передаётся в домен.
- Порт описывает потребность сценария, а не API конкретной библиотеки.
- Транзакция команды охватывает весь обработчик, а не один метод адаптера хранения.

## Удаление аккаунта

`DELETE /api/v1/me` принимает access token пользователя. Идентификатор берётся из `sub`. Для работы endpoint задайте секреты `LOGTO_MANAGEMENT_CLIENT_ID` и `LOGTO_MANAGEMENT_CLIENT_SECRET` от M2M-приложения с доступом `all` к Logto Management API. Для self-hosted используется resource `https://default.logto.app/api` и адрес из `LOGTO_ISSUER` без суффикса `/oidc`. Для Logto Cloud задайте `LOGTO_MANAGEMENT_ENDPOINT` (стандартный адрес tenant) и `LOGTO_MANAGEMENT_RESOURCE`. [Настройка Logto Management API](https://docs.logto.io/integrate-logto/interact-with-management-api)

После сохранения заявки API и MCP отклоняют старые токены пользователя. Ответ `202 Accepted` без тела означает, что аккаунт удалён в Logto и событие `account.deleted` записано в outbox. Обработчик очереди очищает профиль, тренировки, программы, прогресс и активность агента. При `503 account.deletion_pending` сервер сохраняет заявку и повторяет обращение к Logto в фоне. Служебная запись удаления и история outbox содержат идентификатор пользователя.

# PROJECT CONTEXT — order-payment-srv

**Дата сверки:** 2026-12-08  
**Репозиторий:** https://github.com/ValeriiVKovalenko/order-payment-srv  
**Ветка для проверки фактической реализации:** `develop`  
**Состояние:** после TASK-22

> Документ фиксирует состояние, подтверждённое по коду и конфигурации `develop` на дату сверки. При последующей работе сначала проверяй актуальный код. Наличие merged PR или тестовых классов не означает, что тесты повторно запускались в рамках аудита.

## 1. Назначение проекта

`order-payment-srv` — учебный backend-проект, состоящий из двух отдельных Spring Boot приложений:

- `order-srv` — создание и управление заказами;
- `payment-srv` — создание, хранение и получение платежей.

Каждый сервис использует собственную базу данных. Проект предназначен для практики Java Backend разработки: REST API, бизнес-логика, PostgreSQL, JDBC, транзакции, тестирование и инженерные практики.

## 2. Технологический стек

| Область | Технология |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1.0 |
| Build | Gradle Wrapper 9.5.1, multi-module |
| Database | PostgreSQL 16 |
| Data access | Spring JDBC |
| SQL templates | `JdbcTemplate`, `NamedParameterJdbcTemplate` |
| Migrations | Flyway |
| Web | Spring MVC |
| Validation | Jakarta Bean Validation |
| Mapping | MapStruct 1.6.3, где используется |
| Boilerplate | Lombok |
| Tests | JUnit 5, Spring Boot Test, MockMvc, Mockito, Testcontainers |
| Infrastructure | Docker Compose |
| CI | GitHub Actions |

Корневая Gradle group: `com.valerii`.

Основные пакеты:

- `com.valerii.order`
- `com.valerii.payment`

Доступ к данным реализован через явный SQL с Spring JDBC. JPA/Hibernate и Spring Data repositories не используются; их введение требует отдельного согласования.

Денежные значения представляются через `BigDecimal`, не `double` и не `float`.

## 3. Модули и локальное окружение

Корневой Gradle build включает два модуля:

- `order-srv`;
- `payment-srv`.

Локальная инфраструктура описана в `docker-compose.yml`:

- PostgreSQL 16;
- контейнер `order-payment-postgres`;
- опубликованный порт `5432`;
- named volume `postgres_data`;
- init script `docker/postgres/init/01-create-databases.sql`.

Init script создаёт две базы данных:

- `order_db`;
- `payment_db`.

| Сервис | Порт | База данных |
|---|---:|---|
| `order-srv` | 8081 | `order_db` |
| `payment-srv` | 8082 | `payment_db` |

Локальная конфигурация использует development credentials `postgres/postgres`. Это не production-конфигурация. Реальные секреты нельзя добавлять в Git.

Оба сервиса используют Flyway через `application.yml`.

## 4. Архитектура `order-srv`

Сервис использует слоистое разделение ответственности:

- `controller` — REST endpoints;
- `service` — use cases, бизнес-правила и транзакционные границы;
- `repository` — SQL и доступ к PostgreSQL через Spring JDBC;
- `model` — доменные объекты и команды;
- `model/entity` — persistence-модели;
- `model/request`, `model/response` — API DTO;
- `mapper` — преобразование между DTO, domain и entity;
- `exception` / `exceptionhandler` — доменные ошибки и HTTP error mapping;
- `resources/db/migration` — Flyway migrations.

Для чтения заказа вместе с позициями используется `LEFT JOIN` и `OrderResultSetExtractor`, который собирает агрегат заказа с коллекцией позиций.

### 4.1. Модель заказа и статусы

Заказ содержит идентификатор клиента, статус, валюту, общую сумму, временные поля и позиции заказа. Позиция содержит название продукта, количество, цену единицы и сумму позиции.

Создание заказа выполняется через `OrderFactory`: суммы позиций и заказа рассчитываются с использованием `BigDecimal`. Новый заказ получает статус `CREATED`.

Поддерживаемые статусы:

- `CREATED`;
- `PROCESSING`;
- `COMPLETED`;
- `CANCELLED`.

Допустимые переходы:

- `CREATED → PROCESSING`;
- `CREATED → CANCELLED`;
- `PROCESSING → COMPLETED`;
- `PROCESSING → CANCELLED`.

`COMPLETED` и `CANCELLED` — терминальные состояния. Повторная установка текущего статуса идемпотентна: обновление и новая запись истории не выполняются.

При изменении статуса сервис открывает транзакцию, а repository читает статус с блокировкой строки через `SELECT ... FOR UPDATE`. Обновление заказа и запись истории выполняются в одной транзакции.

### 4.2. История статусов

Таблица `order_status_history` хранит реальные изменения статуса:

- `id`;
- `order_id`;
- `old_status`;
- `new_status`;
- `changed_at`.

История сохраняется в той же транзакции, что и обновление статуса. При ошибке записи истории транзакция должна откатить изменение заказа.

Первоначальное создание заказа не создаёт запись `NULL → CREATED`: сохраняются только реальные переходы между статусами.

История возвращается в обратном хронологическом порядке: `changed_at DESC, id DESC`.

## 5. База данных `order_db`

Flyway migrations находятся в `order-srv/src/main/resources/db/migration`:

- `V1__init_order_schema.sql` — начальная таблица `health_check`;
- `V2__order_orderitem.sql` — таблицы `orders` и `order_items`, связь позиций с заказом и индексы;
- `V3__order_created_id_idx.sql` — индекс `orders(created_at DESC, id DESC)`;
- `V4__order_status_history_schema.sql` — таблица истории статусов, FK на `orders(id)` и индекс по `order_id`.

Основные поля таблицы `orders`:

- `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`;
- `customer_id BIGINT NOT NULL`;
- `status VARCHAR(20) NOT NULL`;
- `total_amount NUMERIC(15,2) NOT NULL`;
- `currency CHAR(3) NOT NULL`;
- `created_at TIMESTAMPTZ NOT NULL`;
- `updated_at TIMESTAMPTZ NOT NULL`.

Основные поля таблицы `order_items`:

- `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`;
- `order_id BIGINT NOT NULL` — FK на `orders(id)`;
- `product_name VARCHAR(50) NOT NULL`;
- `quantity INTEGER NOT NULL`;
- `unit_price NUMERIC(15,2) NOT NULL`;
- `line_total NUMERIC(15,2) NOT NULL`.

Основные поля таблицы `order_status_history`:

- `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`;
- `order_id BIGINT NOT NULL` — FK на `orders(id)`;
- `old_status VARCHAR(20) NOT NULL`;
- `new_status VARCHAR(20) NOT NULL`;
- `changed_at TIMESTAMPTZ NOT NULL`.

Не изменять уже применённые Flyway migrations. Изменения схемы оформлять новыми миграциями.

## 6. REST API `order-srv`

Базовый путь: `/api/v1/orders`.

| Method | Endpoint | Назначение |
|---|---|---|
| GET | `/api/v1/orders/{id}` | Получить заказ с позициями |
| GET | `/api/v1/orders` | Получить страницу заказов |
| POST | `/api/v1/orders` | Создать заказ |
| PATCH | `/api/v1/orders/{id}/status` | Изменить статус заказа |
| GET | `/api/v1/orders/{id}/status-history` | Получить историю статусов |

### 6.1. Список заказов

Параметры:

- `page` — номер страницы, по умолчанию `0`, минимальное значение `0`;
- `size` — размер страницы, по умолчанию `20`, диапазон от `1` до `100`;
- `customerId` — необязательный положительный фильтр по клиенту;
- `status` — необязательный фильтр по статусу заказа.

Сортировка: `created_at DESC, id DESC`.

Ответ содержит `size`, `page`, `totalElements`, `totalPages`, `hasNext`, `hasPrevious` и `content`.

### 6.2. Создание заказа

`POST /api/v1/orders` принимает клиента, валюту и непустой список позиций. Успешное создание возвращает `201 Created`, заголовок `Location` с URI созданного заказа и представление заказа в теле ответа.

### 6.3. Изменение статуса

`PATCH /api/v1/orders/{id}/status` принимает новый статус. При успешном изменении возвращает `204 No Content`.

### 6.4. История статусов

`GET /api/v1/orders/{id}/status-history` возвращает список переходов с `fromStatus`, `toStatus`, `changedAt`.

- существующий заказ без истории — `200 OK` с пустым массивом;
- несуществующий заказ — `404 Not Found`;
- некорректный ID — `400 Bad Request`.

### 6.5. HTTP error mapping

По текущим обработчикам:

- неизвестный заказ — `404`;
- некорректный запрос, параметры или статус — `400`;
- запрещённый переход статуса — `409`;
- недопустимая сумма заказа — `422`;
- нарушение доменного инварианта — `500`.

При изменении exception handlers сверять фактические HTTP-коды с кодом и тестами.

## 7. Архитектура `payment-srv`

payment-srv — отдельное Spring Boot приложение с собственной базой payment_db. Отвечает за выполнение use cases создания платежа, получения платежей и изменения статуса платежа.
Сервис содержит бизнес-логику изменения статуса, проверяет допустимость переходов и обеспечивает выполнение операции в транзакции.
Основные компоненты:

- `controller/PaymentController` — REST endpoints;
- `service/PaymentService`, `PaymentServiceImpl` — use cases создания платежа, получения платежей, изменения статуса и получения истории статусов;
- `repository/PaymentRepository`, `PaymentRepositoryImpl` — persistence платежей и истории статусов через `NamedParameterJdbcTemplate`;
- `model/domain/Payment` — доменная модель;
- `model/domain/PageData<T>` — доменная модель страницы с content и pagination metadata;
- `model/entity/PaymentEntity` — persistence-модель платежа;
- `model/entity/PaymentStatusHistoryEntity` — persistence-модель записи истории статуса;
- `model/domain/PaymentStatusHistory` — доменная модель записи истории статуса;
- `model/enums/PaymentStatus` — статусы платежа;
- `model/command/CreatePaymentCommand` — команда создания;
- `model/filter/PaymentFilterDto` — фильтры получения платежей по `orderId` и `status`;
- `model/request/PageRequestParamDto` — параметры страницы и вычисление offset;
- `model/request`, `model/response` — REST DTO, включая `PageResponseDto<T>`;
- `mapper` — преобразование request DTO, command, domain и response DTO; `PageResponseMapper` преобразует `PageData<T>` в `PageResponseDto<T>`;
- `exception` / `exceptionhandler` — ошибки и HTTP error mapping;
- `resources/db/migration` — Flyway migrations.

### 7.1. Модель платежа

`Payment` содержит:

- `id`;
- `orderId`;
- `amount`;
- `currency`;
- `status`;
- `createdAt`;
- `updatedAt`.

Статусы `PaymentStatus`:

- `PENDING`;
- `SUCCEEDED`;
- `FAILED`.

| Текущий статус | Новый статус | Результат |
|---|---|---|
| `PENDING` | `SUCCEEDED` | Разрешён |
| `PENDING` | `FAILED` | Разрешён |
| `SUCCEEDED` | `FAILED` | Запрещён |
| `SUCCEEDED` | `PENDING` | Запрещён |
| `FAILED` | `SUCCEEDED` | Запрещён |
| `FAILED` | `PENDING` | Запрещён |

`SUCCEEDED` и `FAILED` являются терминальными состояниями.

Повторная установка текущего статуса идемпотентна: SQL UPDATE не выполняется.

Фабричный метод `Payment.create(...)` создаёт платёж со статусом `PENDING`.

`PaymentEntity` представляет persistence-запись; поле статуса в entity хранится как строка. Преобразование между entity и domain выполняет `PaymentDomainMapper`.

### 7.2. Persistence

`PaymentRepository` предоставляет операции:

- `save(Payment payment)` — сохраняет платёж и возвращает `PaymentEntity`;
- `findById(Long id)` — возвращает `Optional<PaymentEntity>`;
- `findAll(PaymentFilterDto filter, Integer size, Long offset)` — возвращает страницу платежей с учётом фильтра и параметров SQL-пагинации;
- `findPaymentTotalElements(PaymentFilterDto filter)` — возвращает общее количество платежей, соответствующих фильтру;
- `findStatusById(Long id)` — читает текущий статус платежа с блокировкой строки через `SELECT ... FOR UPDATE`;
- `updateStatusById(Long id, String status)` — обновляет статус платежа и `updated_at`;
- `saveStatusHistory(Long id, String oldStatus, String newStatus)` — сохраняет запись о реальном изменении статуса;
- `existsById(Long id)` — проверяет существование платежа;
- `findStatusHistoryById(Long id)` — возвращает список записей истории статусов платежа.

Изменение статуса выполняется в транзакции. Чтение текущего статуса и последующее обновление защищены блокировкой строки. При реальном изменении статуса обновление `payments` и вставка записи в `payment_status_history` выполняются в одной транзакции. Повторная установка текущего статуса завершается без UPDATE и без INSERT истории.

Реализация использует `NamedParameterJdbcTemplate` и PostgreSQL SQL. Для вставки платежа используется `INSERT ... RETURNING`, чтобы получить запись с generated ID и временными полями.

Для получения списка платежей `PaymentRepositoryImpl` формирует общую WHERE-часть из доступных условий `order_id` и `status`. Эта часть используется и в SELECT-запросе, и в COUNT-запросе, чтобы общее количество соответствовало применённым фильтрам. Выборка страницы использует `LIMIT :size OFFSET :offset`.

Список платежей сортируется по `created_at DESC, id DESC`; история статусов — по `changed_at DESC, id DESC`.

### 7.3. REST API `payment-srv`

Базовый путь: `/api/v1/payments`.

| Method | Endpoint | Назначение |
|---|---|---|
| POST | `/api/v1/payments` | Создать платёж |
| GET | `/api/v1/payments/{id}` | Получить платёж по ID |
| GET | `/api/v1/payments` | Получить страницу платежей с фильтрацией |
| PATCH | `/api/v1/payments/{id}/status` | Изменить статус платежа |
| GET | `/api/v1/payments/{id}/status-history` | Получить историю изменения статусов платежа |

**Создание платежа**

`POST /api/v1/payments` принимает:

- `orderId` — обязательный положительный `Long`;
- `amount` — обязательный положительный `BigDecimal`, до 13 целых и 2 дробных знаков;
- `currency` — обязательная строка из трёх заглавных букв.

Успешное создание возвращает `201 Created`, заголовок `Location` с URI созданного платежа и `PaymentResponseDto` в теле. Новый платёж получает статус `PENDING`.

**Получение платежа по ID**

`GET /api/v1/payments/{id}` принимает положительный ID. Успех возвращает `200 OK` с `PaymentResponseDto`; отсутствие платежа обрабатывается как `404 Not Found`. Некорректный ID возвращает `400 Bad Request`.

**Получение платежей с фильтрацией и пагинацией**

`GET /api/v1/payments` возвращает `PageResponseDto<PaymentResponseDto>`.

Параметры запроса:

| Параметр | Обязательный | Значение по умолчанию | Ограничения |
|---|---|---|---|
| `orderId` | Да | — | Положительный `Long` |
| `status` | Нет | — | `PENDING`, `SUCCEEDED` или `FAILED`; значение должно точно совпадать с именем enum, регистр учитывается |
| `page` | Нет | `0` | Неотрицательное целое число; нумерация с нуля |
| `size` | Нет | `20` | Целое число от `1` до `100` включительно |

Пример запроса:

```http
GET /api/v1/payments?orderId=123&status=SUCCEEDED&page=0&size=20
```

`orderId` обязателен. Если `status` не передан, платежи выбираются без фильтра по статусу. Неизвестное значение статуса, в том числе с другим регистром, приводит к `400 Bad Request`. Отсутствующий или некорректный `orderId`, отрицательный `page`, а также `size` вне диапазона `1..100` также приводят к `400 Bad Request`.

Ответ `200 OK` содержит поля:

- `content` — список `PaymentResponseDto` текущей страницы;
- `page` — номер страницы;
- `size` — размер страницы;
- `totalElements` — общее количество записей, соответствующих фильтру;
- `totalPages` — общее количество страниц;
- `hasNext` — наличие следующей страницы;
- `hasPrevious` — признак предыдущей страницы (`page > 0`).

Если подходящих платежей нет, возвращается `200 OK` с пустым `content` и нулевыми `totalElements` и `totalPages`. Если запрошенная страница выходит за пределы результата, возвращается `200 OK` с пустым `content` и рассчитанными pagination metadata.

Поля элемента `content` (`PaymentResponseDto`): `id`, `orderId`, `amount`, `currency`, `status`, `createdAt`, `updatedAt`.

**Изменение статуса платежа**

`PATCH /api/v1/payments/{id}/status` принимает:
```
{
  "status": "SUCCEEDED"
}
```

Успешное изменение возвращает `204 No Content`.

Повторная установка текущего статуса также возвращает `204 No Content`, при этом SQL UPDATE и запись в историю не выполняются.

**История статусов платежа**

`GET /api/v1/payments/{id}/status-history` возвращает историю изменения статусов указанного платежа. Элемент ответа содержит `oldStatus`, `newStatus` и `changedAt`; внутренние `id` записи истории и `paymentId` в response DTO не включаются.

- существующий платёж без истории — `200 OK` с пустым массивом;
- несуществующий платёж — `404 Not Found`;
- некорректный ID — `400 Bad Request`.

Записи возвращаются в порядке `changed_at DESC, id DESC`.

### 7.4. HTTP error mapping

- некорректные параметры и request validation — `400 Bad Request`;
- платёж не найден — `404 Not Found`;
- недопустимый переход статуса — `409 Conflict`;
- некорректное значение статуса, обнаруженное в БД, — `500 Internal Server Error`;

Последний случай соответствует обработке DataConsistencyException: некорректные данные, уже находящиеся в БД, не должны интерпретироваться как ошибка клиентского запроса.

Ответ ошибки формируется через `ApiErrorResponseDto` с полями `timestamp`, `status`, `error`, `message`, `path`.

## 8. База данных `payment_db`

Flyway migrations находятся в `payment-srv/src/main/resources/db/migration`:

- `V1__init_payment_schema.sql` — начальная таблица `health_check`;
- `V2__payments_schema.sql` — таблица `payments` и индекс по `order_id`;
- `V3__payment_status_history.sql` — таблица `payment_status_history`, ограничения целостности и индекс по `payment_id`.

Таблица `payments` содержит:

- `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`;
- `order_id BIGINT NOT NULL`;
- `amount NUMERIC(15,2) NOT NULL`;
- `currency CHAR(3) NOT NULL`;
- `status VARCHAR(20) NOT NULL`;
- `created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()`;
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()`.

Для `order_id` создан индекс `payments_order_id_index`.

Таблица `payment_status_history` содержит:

- `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`;
- `payment_id BIGINT NOT NULL` — FK на `payments(id)`;
- `old_status VARCHAR(20) NOT NULL`;
- `new_status VARCHAR(20) NOT NULL`;
- `changed_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()`.

Для `payment_id` создан индекс. CHECK constraints ограничивают значения `old_status` и `new_status` допустимыми статусами платежа и запрещают запись перехода, в котором старый и новый статусы совпадают. FK не задаёт `ON DELETE CASCADE`, поэтому наличие записей истории препятствует удалению соответствующего платежа.

В таблице `payments` нет FK на `orders`: сервисы используют разные базы данных. Наличие `orderId` в платеже само по себе не означает, что `payment-srv` проверяет существование заказа через базу `order_db`.

Не изменять уже применённые Flyway migrations. Изменения схемы оформлять новыми миграциями.

## 9. Тестирование

В проекте используются JUnit 5, Spring Boot Test, MockMvc, Mockito и Testcontainers с PostgreSQL 16.

Для `order-srv` тестами представлены controller, domain model, factory, mapper, service, repository и integration scenarios. В частности, существуют тесты REST API, валидации, переходов статусов, истории, concurrency и интеграции с PostgreSQL.

Для `payment-srv` существуют:

- `FlywayMigrationTest` — проверка Flyway migrations;
- `PaymentIntegrationRepositoryTest` — integration tests repository;
- `PaymentControllerTest` — REST endpoints и validation, включая параметры фильтрации и пагинации, response metadata и ограничения `page`/`size`;
- `PaymentServiceTest` — service layer, включая получение платежей с фильтром по `orderId` и `status`, без фильтра по статусу и при пустом результате;
- `PaymentIntegrationTest` — integration tests сценариев создания и получения платежей, фильтрации по статусу и `orderId`, пагинации (включая вторую страницу и страницу за пределами результата), а также изменения статуса;
- `PageDataTest` — проверка расчёта pagination metadata для пустого результата, результатов меньше и равных размеру страницы, первой, промежуточной и последней страниц, а также страницы за пределами результата;
- `PaymentTestData` — тестовые данные;
- `PaymentServiceConcurrencyIntegrationTest` — проверка конкурентного изменения статуса платежа;
- repository tests покрывают сохранение и чтение истории статусов;
- проверяются допустимые переходы `PENDING → SUCCEEDED` и `PENDING → FAILED`;
- проверяются идемпотентные вызовы, запрещённые переходы, отсутствие записи истории при создании платежа и при отсутствии реального изменения статуса;
- integration test проверяет rollback изменения `payments`, если сохранение записи в `payment_status_history` завершается ошибкой;
- concurrency test использует PostgreSQL Testcontainers для проверки поведения при конкурентном изменении статуса.
- `TestcontainersConfiguration` — конфигурация PostgreSQL Testcontainers.



Для integration tests используется PostgreSQL 16 через Testcontainers.

Наличие тестов в репозитории не доказывает их успешный запуск в рамках текущей сверки. Не утверждать, что `./gradlew test` или `./gradlew clean build` прошли, если запуск не был выполнен или пользователь не предоставил результат.

## 10. CI

В `.github/workflows/ci.yml` настроен GitHub Actions workflow:

- запуск при push в ветки `TASK-*` и `develop`;
- запуск при pull request в `develop`;
- runner `ubuntu-latest`;
- Temurin JDK 21;
- Gradle cache;
- запуск `./gradlew clean build`;
- Docker доступен для Testcontainers.

Документ описывает конфигурацию workflow, а не результат конкретного CI run.

## 11. Архитектурные ограничения и принципы

- `order-srv` и `payment-srv` — отдельные Spring Boot приложения.
- У каждого сервиса собственная база данных.
- Не обращаться напрямую к таблицам другой базы данных как к способу интеграции сервисов.
- Использовать Spring JDBC и явный SQL.
- Не вводить JPA/Hibernate или Spring Data без отдельного согласования.
- Денежные значения представлять через `BigDecimal`.
- Изменения схемы БД оформлять Flyway migrations.
- Не изменять уже применённые миграции.
- Бизнес-правила размещать в service/domain слоях, а не в controller.
- Транзакционные границы должны соответствовать бизнес-операциям.
- Не добавлять архитектурные паттерны и инфраструктурные технологии без обоснованной необходимости.
- Не изменять согласованные бизнес-правила, API contracts, архитектурные границы и модель данных без обсуждения.

## 12. Git workflow и источники истины

Репозиторий: `ValeriiVKovalenko/order-payment-srv`.

- `develop` — актуальная рабочая ветка проекта.
- `master` — устаревшая bootstrap-ветка; не использовать её как источник актуального состояния проекта.
- Рабочий процесс: feature branch `TASK-n` → Pull Request в `develop` → Code Review → merge.
- Изменения исходного кода и относящейся к ним документации должны проходить в одном MR, если задача требует обновления документации.

При анализе проекта:

1. Сначала проверять актуальный commit ветки `develop`.
2. Фактический код, конфигурацию и Flyway migrations использовать как источник состояния реализации.
3. `docs/PROJECT_CONTEXT.md` описывает подтверждённую архитектуру и технические ограничения.
4. `docs/ROADMAP.md` описывает историю задач и согласованное направление дальнейшей работы.
5. Последние явно согласованные пользователем решения являются источником требований, ещё не отражённых в коде.
6. При расхождении кода, документации и согласованных требований не выбирать вариант самостоятельно: описать расхождение и запросить уточнение.
7. Наличие merged PR не означает, что тесты повторно запускались в рамках аудита.

История выполненных задач и правила её ведения находятся в [ROADMAP.md](./ROADMAP.md).

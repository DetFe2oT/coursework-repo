# TourneyHub

Веб-приложение для любительских турниров на выбывание. Организатор регистрирует 4, 8 или 16 команд, проводит жеребьёвку и вводит счёт. Зритель по публичной ссылке следит за сеткой от первого раунда до финала.

Индивидуальная курсовая работа · [Валентин Малов](https://github.com/DetFe2oT)

[Запуск](#локальный-запуск) · [Архитектура](#архитектура) · [API](#api-турниров) · [Тесты](#тесты) · [Мониторинг](#мониторинг) · [Публикация образов](#публикация-образов)

| Организатор перед полуфиналами | Зритель после финала |
| --- | --- |
| [![Два полуфинала готовы к вводу счёта](docs/screenshots/organizer.png)](docs/screenshots/organizer.png) | [![Волки выиграли финал со счётом 3:2. Их путь выделен синим](docs/screenshots/viewer.png)](docs/screenshots/viewer.png) |

## Локальный запуск

Из корня репозитория выполните команды ниже. Для сборки и запуска достаточно Docker с Docker Compose. JDK и Maven уже есть в сборочном образе.

```bash
cp .env.example .env
docker compose up --build --wait
docker compose ps
```

Создайте `.env` только при первом запуске. Для повторного запуска используйте `docker compose up --build --wait`. На чистой машине первый запуск займёт время на загрузку образов и Maven-зависимостей.

| Что открыть | Адрес по умолчанию | Переменная в `.env` |
| --- | --- | --- |
| Приложение | [TourneyHub](http://localhost:18080/) | `TOURNAMENT_PORT` |
| Состояние основного сервиса и БД | [Проверка tournament-service](http://localhost:18080/actuator/health) | `TOURNAMENT_PORT` |
| Состояние сервиса сетки | [Проверка bracket-service](http://localhost:8081/actuator/health) | `BRACKET_PORT` |
| Метрики | [Цели Prometheus](http://localhost:9090/targets) | `PROMETHEUS_PORT` |
| Дашборд | [Grafana](http://localhost:3000/) | `GRAFANA_PORT` |

Дождитесь состояния `healthy` у всех шести контейнеров. Порты привязаны к `127.0.0.1`. Для локальной демонстрации откройте ссылку зрителя на этом же компьютере в другой вкладке.

Команда `docker compose down` останавливает проект и сохраняет тома `postgres-data` и `prometheus-data`. Параметры `POSTGRES_DB`, `POSTGRES_USER` и `POSTGRES_PASSWORD` применяются при создании пустой БД. Ключ `--volumes` при остановке удалит и турниры, и историю метрик.

## Техническое задание

Турнир проходит по олимпийской системе. Победитель пары проходит дальше, проигравшая команда выбывает. Организатор и зритель используют разные ссылки.

1. На главной странице нажмите **Создать турнир**, укажите название, дисциплину и дату. Сразу сохраните закрытую ссылку организатора. Она выдаётся один раз и позволяет в том числе удалить турнир.
2. Добавьте команды. В черновике (`DRAFT`) можно менять параметры турнира, переименовывать и удалять команды. Названия в пределах турнира должны быть уникальны без учёта регистра и пробелов по краям.
3. Нажмите **Провести жеребьёвку**. Участники случайно распределятся по парам, состав заблокируется (`IN_PROGRESS`). До первого результата можно сбросить сетку и повторить жеребьёвку.
4. Нажмите **Ввести счёт** в матче с двумя соперниками. Допускаются целые неотрицательные числа. Ничья и повторная запись запрещены. Победитель автоматически занимает своё место в следующем раунде.
5. После финала турнир получает статус `FINISHED`. Для восьми команд это семь матчей и один чемпион. Кнопка **Ссылка для зрителей** даёт публичный адрес. Зритель может нажать **Обновить** и выбрать команду, чтобы выделить её путь по сетке.

На главной странице турниры можно искать по названию и дисциплине, а также фильтровать по статусу. На телефоне сетку можно прокручивать по горизонтали. После перезапуска приложения состав, пары и все результаты сохраняются.

## Архитектура

![Организатор и зритель открывают приложение в браузере. Основной сервис вызывает сервис сетки и работает с PostgreSQL и Redis. Prometheus собирает метрики обоих сервисов для Grafana](architecture.svg)

[Исходник PlantUML](architecture.puml) · [tournament-service](tournament-service) · [bracket-service](bracket-service)

`tournament-service` отдаёт страницы, проверяет права и хранит турнир. Для жеребьёвки он передаёт в `bracket-service` идентификаторы команд. Для записи счёта он отправляет участников матча, результат, позицию и признак финала. Сервис сетки рассчитывает пары или победителя без своей БД.

**Продвижение победителя.** Позиции матчей в раунде считаются с нуля. Победитель матча `i` переходит в матч `i / 2` следующего раунда с целочисленным делением. Чётная позиция заполняет первое место, нечётная — второе. Например, победители четвертьфиналов 2 и 3 встречаются в полуфинале 1.

**Одновременная запись.** [Сервис матчей](tournament-service/src/main/java/ru/malov/tournament/service/MatchService.java) запрашивает расчёт по HTTP до блокировки строки турнира. Затем в транзакции повторно проверяет состояние матча и сохраняет счёт и переход победителя вместе. Если два запроса записывают один матч, один получает `409`. Два разных матча могут успешно заполнить оба места в полуфинале. При недоступности сервиса сетки запрос возвращает `503` без частичной записи.

**Публичная сетка.** [Кэш](tournament-service/src/main/java/ru/malov/tournament/service/BracketCache.java) хранит непустую сетку в Redis до 30 секунд. Ключ `brackets::{id}:{version}` включает версию турнира из PostgreSQL. После фиксации изменения сервис удаляет старый ключ. Даже если запоздавший запрос запишет прежнюю сетку, новый запрос прочитает актуальную версию. При сбое Redis матчи загружаются из PostgreSQL.

### Технологии и их назначение

| Технологии | Задача в проекте |
| --- | --- |
| Java 25, Spring Boot, Maven | Два исполняемых приложения в одной многомодульной сборке |
| Spring Web, RestClient, Bean Validation | REST API, HTTP-вызовы между сервисами и проверка полей запроса |
| PostgreSQL 18, Spring Data JDBC, Flyway | Турниры, участники, связи матчей и [миграции схемы](tournament-service/src/main/resources/db/migration) |
| Redis 7, Spring Cache | Кэширование публичной сетки после первого чтения |
| HTML, CSS, JavaScript, Fetch API | [Страницы организатора и зрителя](tournament-service/src/main/resources/static), формы и отрисовка раундов |
| OpenAPI, Swagger UI | Описание запросов и проверка API из браузера |
| JUnit, Testcontainers | Проверка правил сетки, репозиториев и API на временной PostgreSQL |
| Docker, Docker Compose | Сборка двух образов и совместный запуск шести контейнеров |
| Actuator, Micrometer, Prometheus, Grafana | Состояние сервисов, измерения, история и графики |
| GitHub Actions, GHCR | Проверка изменений и публикация прошедших тесты образов |

Вне Compose укажите `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` и `SPRING_DATASOURCE_PASSWORD` для `tournament-service`. По умолчанию он слушает порт 8080 и вызывает `bracket-service` по адресу `http://localhost:8081`. Адрес задаётся в `BRACKET_SERVICE_URL`. Для отдельного Redis используются `SPRING_DATA_REDIS_HOST` и `SPRING_DATA_REDIS_PORT`. Для отключения кэша задайте `SPRING_CACHE_TYPE=none`.

## API турниров

[Swagger UI](http://localhost:18080/swagger-ui/index.html) · [OpenAPI JSON](http://localhost:18080/v3/api-docs)

При создании турнира API возвращает `201 Created`. Заголовок `Location` содержит путь к JSON турнира, `X-Organizer-Link` — закрытую ссылку, `X-Organizer-Token` — токен для изменения данных. В Swagger UI вставьте токен через **Authorize**.

В закрытой ссылке токен находится после `#`. Браузер передаёт его в заголовке `X-Organizer-Token`. В БД хранится хеш токена. Публичный адрес имеет вид `/tournament.html?id=1`.

| Путь | Доступные операции |
| --- | --- |
| `/api/tournaments` | `POST` создаёт черновик. `GET` возвращает список по убыванию даты, можно передать `?status=DRAFT` |
| `/api/tournaments/{id}` | `GET` открывает турнир, `PUT` меняет черновик, `DELETE` удаляет турнир со всеми командами и матчами |
| `/api/tournaments/{id}/organizer` | `GET` проверяет токен организатора |
| `/api/tournaments/{id}/teams` | `GET` показывает команды, `POST` добавляет команду |
| `/api/tournaments/{id}/teams/{teamId}` | `PUT` переименовывает команду, `DELETE` удаляет её |
| `/api/tournaments/{id}/bracket` | `GET` читает матчи, `POST` проводит жеребьёвку, `DELETE` сбрасывает сетку до первого результата |
| `/api/tournaments/{id}/matches/{matchId}/result` | `POST` записывает счёт матча в статусе `READY` |

### Пример через HTTP

Следующий пример для Bash, curl 8 и jq создаёт отдельный турнир. Используйте один терминал для всех команд. Значения `path` и `token` берутся из ответа сервера.

```bash
base=http://localhost:18080
read -r path token < <(curl -fsS -o /dev/null \
  -w '%header{location} %header{x-organizer-token}\n' \
  --json '{"name":"Весенний кубок","discipline":"CS2","tournamentDate":"2027-05-01"}' \
  "$base/api/tournaments")
url="$base$path"

for name in Тайга Волки Полюс Метеор; do
  curl -fsS -H "X-Organizer-Token: $token" \
    --json "{\"name\":\"$name\"}" "$url/teams" | jq
done

curl -fsS -X POST -H "X-Organizer-Token: $token" "$url/bracket" | jq
```

Публичным запросом найдите первый готовый матч. Запишите результат от имени организатора и проверьте переход победителя в финал.

```bash
match=$(curl -fsS "$url/bracket" | jq -r 'first(.[] | select(.status == "READY")) | .id')
curl -fsS -H "X-Organizer-Token: $token" \
  --json '{"firstTeamScore":0,"secondTeamScore":2}' "$url/matches/$match/result" | jq
curl -fsS "$url/bracket" | jq
```

В ответе `winnerId` равен `secondTeamId`. Финал имеет `nextMatchId: null` и остаётся в состоянии `WAITING` до окончания второго полуфинала. Для удаления созданного примера выполните `curl -fsS -X DELETE -H "X-Organizer-Token: $token" "$url"`.

Ошибки возвращаются в формате `application/problem+json`. Поле `detail` объясняет причину, при ошибке валидации `fields` перечисляет некорректные поля. Типичные коды — `400` при ничьей, `403` при отсутствии прав, `404` для неизвестного турнира и `409` при повторной записи результата.

## Тесты

Для тестов нужны JDK 25, Maven и работающий Docker. Из корня выполните `mvn -B clean verify`. Testcontainers поднимет PostgreSQL 18 и Flyway применит миграции. Тесты репозиториев и API откатывают изменения после каждого теста. Проверки расчёта сетки работают без БД.

После запуска Compose отдельно выполните два сценария [TournamentLifecycleIT](tournament-service/src/test/java/ru/malov/tournament/controller/TournamentLifecycleIT.java).

```bash
mvn -B -ntp -pl tournament-service -Dtest=TournamentLifecycleIT test
```

Первый сценарий проверяет права зрителя и проводит восемь команд через семь матчей. Второй отправляет результаты параллельно в один и в разные матчи. Оба удаляют свои турниры после проверки. Для другого порта передайте `-Dtourneyhub.url=http://127.0.0.1:18081` с нужным адресом.

CI включает дополнительную проверку сохранности данных. После четвертьфиналов тест пересоздаёт PostgreSQL, Redis и оба сервиса с сохранением тома БД. Для повторения используйте отдельный проект Compose и свободные порты из `.env.example`. Предварительно остановите основной проект на этих портах.

```bash
docker compose --env-file .env.example -p tourneyhub-ci up --build --wait
mvn -B -ntp -pl tournament-service -Dtest=TournamentLifecycleIT \
  -Dtourneyhub.restartProject=tourneyhub-ci test
docker compose --env-file .env.example -p tourneyhub-ci down
```

## Мониторинг

[Prometheus](http://localhost:9090/targets) каждые 5 секунд опрашивает `/actuator/prometheus` обоих сервисов. Оба источника должны быть в состоянии `UP`. [Grafana](http://localhost:3000/) открывает [дашборд TourneyHub](monitoring/grafana/dashboards/tourneyhub.json) в режиме просмотра без входа. Настройки источника и панелей загружаются автоматически.

После турнира из восьми команд на свежем запуске счётчики покажут семь матчей и один финал. Значения относятся к текущему запуску сервисов. Несколько раз обновите страницу зрителя, чтобы увидеть обращения к Redis.

[![Девять панелей Grafana после финала](docs/screenshots/grafana.png)](docs/screenshots/grafana.png)

| Метрика | Что измеряет |
| --- | --- |
| `http_server_requests_seconds_count` | HTTP-запросы по маршрутам и кодам ответа |
| `tourneyhub_bracket_draw_seconds_sum` и `_count` | Суммарное время и число жеребьёвок |
| `tourneyhub_matches_finished_total` | Записанные результаты |
| `tourneyhub_tournaments_finished_total` | Завершённые финалы |
| `cache_gets_total{cache="brackets"}` | Попадания и промахи кэша |

## Публикация образов

[GitHub Actions](.github/workflows/ci.yml) проверяет pull request и изменения в `main`. Сначала выполняются Maven-тесты, сборка образов, запуск Compose и сценарии по HTTP. При успешном push в `main` задача `publish` получает проверенную пару образов из артефакта и отправляет их в GHCR с тегами полного SHA коммита и `latest`. Только у этой задачи есть право `packages: write`.

Для запуска готовых образов нужен клон с `docker-compose.yml`, каталогом `monitoring/` и файлом `.env`. Дождитесь успешной публикации выбранного коммита. Если пакеты закрыты, сначала войдите в реестр командой `docker login ghcr.io` с доступом на чтение.

```bash
tag=$(git rev-parse HEAD)
registry=ghcr.io/detfe2ot/coursework-repo
export TOURNAMENT_IMAGE="$registry/tournament-service:$tag"
export BRACKET_IMAGE="$registry/bracket-service:$tag"
docker compose pull tournament-service bracket-service
docker compose up --no-build --wait
docker compose ps
unset TOURNAMENT_IMAGE BRACKET_IMAGE
```

Одинаковый SHA фиксирует версии двух сервисов. Для демонстрации используйте локальный запуск. Автоматический деплой на внешний сервер не настроен.

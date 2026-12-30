# 같이타요 (Tayo) — Backend 🚗

> Campus carpool matching for Handong students: drivers post rides, classmates join, everyone splits the fare.
> 한동대 학생 전용 카풀 매칭 서비스의 백엔드입니다.

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![JPA](https://img.shields.io/badge/Spring_Data_JPA-59666C?style=flat-square)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=flat-square&logo=mysql&logoColor=white)
[![CI](https://github.com/naim-kim/tayo_BE/actions/workflows/ci.yml/badge.svg)](https://github.com/naim-kim/tayo_BE/actions/workflows/ci.yml)

**Period:** 2025.04 – 2025.05 · **App:** [tayo_FE (Flutter)](https://github.com/naim-kim/tayo_FE)

| Member | Role |
|---|---|
| [Naim Kim](https://github.com/naim-kim) | Backend (all) + Frontend |
| [Donggun Cho](https://github.com/Dongun614) | Frontend |

## Screens

![App screens: login, ride list, fixed rides, new ride](docs/screenshots/app-screens-phone.png)

![API docs (Swagger UI)](docs/screenshots/api-docs.png)

<sub>The app is <a href="https://github.com/naim-kim/tayo_FE">tayo_FE</a> running against this backend locally, with sample rides.</sub>

## Domain

```
User (host) 1 ──< Ride >── * Guest ── User
```

- **Ride** — type (`ONEWAY`, `FIXED` recurring, `TAXI` share), date range, departure time, list of stops, price, seat count, announcement
- **Guest** — a user joining a ride, with **payment status** so the host can track who has paid
- Upcoming-ride queries, filterable by ride type

## API

| Resource | Endpoints |
|---|---|
| Users | `POST/GET/PATCH/DELETE /api/users` · `GET /api/users/email/{email}` |
| Rides | `POST /api/rides` · `GET /api/rides/{id}` · `GET /api/rides/upcoming` · `GET /api/rides/upcoming/type/{type}` · `GET /api/rides/host/{hostId}` · `PATCH/DELETE /api/rides/{id}` |
| Guests | `POST /api/guests` · `GET /api/guests/ride/{rideId}` · `GET /api/guests/user/{userId}` · `PATCH /api/guests/{id}/payment-status` · `DELETE /api/guests/{id}` |

Swagger UI: `/swagger-ui/index.html`

### Rules and errors

Request bodies are validated (`jakarta.validation`); errors come back as
[RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details.

| Status | When |
|---|---|
| `400` | invalid body, e.g. `guestNumber` outside 1–10, `departureTime` not `HH:mm`, more than 6 stops; field messages in `errors` |
| `404` | user, ride or guest not found |
| `409` | joining a **full ride**, joining the same ride twice, lowering seats below the guests already joined, duplicate email |

Joining a ride and updating it both start by locking the ride row
(`SELECT … FOR UPDATE`), so seat checks on one ride run one at a time. The lock comes
before any other read: under MySQL's `REPEATABLE READ`, an earlier plain `SELECT`
would fix the snapshot and hide guests who joined during the wait.

## Structure

```
hgu.tayo_be
├─ user/       entity · DTO · repository · service · controller
├─ ride/
├─ guest/
├─ config/     CORS, Swagger
└─ exception/  domain exceptions + global handler (404 / 409 / 400)
```

## Run

```bash
# set spring.datasource.* in application.properties (MySQL)
./gradlew bootRun
```

## Tests

```bash
./gradlew test        # in-memory H2, no database needed

docker run -d --name tayo-test-mysql -p 3306:3306 \
  -e MYSQL_ALLOW_EMPTY_PASSWORD=yes -e MYSQL_DATABASE=tayo_test mysql:8.4
./gradlew mysqlTest   # seat races on real MySQL
```

- `test` covers ride creation, joining, the full-ride `409`, payment-status updates,
  validation errors and a basic join race.
- `mysqlTest` covers the races H2 can't show: riders competing for the last seats, the
  same user joining twice at once, and lowering seats while someone joins. It recreates
  its tables, so use a throwaway database; `MYSQL_TEST_URL` overrides the address.

CI runs both on every push and pull request.

## Next steps
- Authentication (currently identified by email)

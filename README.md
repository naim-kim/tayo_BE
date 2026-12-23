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

Seat count is enforced under a row lock on the ride (`SELECT … FOR UPDATE`), so
two people can't take the last seat at the same moment.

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
./gradlew test
```

Tests run on the `test` profile with in-memory H2 (MySQL mode), so no database
is needed. They cover ride creation, joining, the full-ride `409`, payment-status
updates, validation errors, and a concurrency test where six users race for two
seats. CI runs `./gradlew build` on every push and pull request.

## Next steps
- Authentication (currently identified by email)

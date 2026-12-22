# 같이타요 (Tayo) — Backend 🚗

> Campus carpool matching for Handong students: drivers post rides, classmates join, everyone splits the fare.
> 한동대 학생 전용 카풀 매칭 서비스의 백엔드입니다.

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![JPA](https://img.shields.io/badge/Spring_Data_JPA-59666C?style=flat-square)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?style=flat-square&logo=mysql&logoColor=white)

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

## Structure

```
hgu.tayo_be
├─ User/    entity · DTO · repository · service · controller
├─ ride/
├─ Guest/
├─ config/  CORS, Swagger
└─ exception/  AlreadyExists, ResourceNotFound
```

## Run

```bash
# set spring.datasource.* in application.properties (MySQL)
./gradlew bootRun
```

## Next steps
- Authentication (currently identified by email)
- Seat-count validation when guests join
- Package naming cleanup (`User`/`Guest` → lowercase) and tests

# Simple Bank

[![CI](https://github.com/theanhtong/simplebank-springboot/actions/workflows/ci.yml/badge.svg)](https://github.com/theanhtong/simplebank-springboot/actions/workflows/ci.yml)

A small banking REST API built with Java and Spring Boot.
Users can register, log in, check their balance, transfer money and view their history.

> **Note:** This is a personal learning project, not a real banking product.
> Please do not use it with real money or real user data.

## Features

- Register and log in with JWT
- Stay logged in with a refresh token, and log out per device
- Login is locked for 15 minutes after 5 wrong passwords
- Change the password, which logs out all other devices
- Update the profile
- Each user has one VND account
- Bankers can deposit money into an account
- Transfer money between accounts
- Transaction history with paging, showing who sent or received the money

## Tech stack

Java 21, Spring Boot 4, Spring Security, Spring Data JPA, PostgreSQL 17,
Redis, Flyway, Swagger, Docker, JUnit 5, Testcontainers

## Safe money transfers

- **All or nothing:** a transfer runs in one database transaction.
- **No lost updates:** account rows are locked before the balance is read.
- **No deadlocks:** the account with the lower ID is always locked first.
- **No double transfers:** a retry with the same `Idempotency-Key` header moves the money only once.
- **Tested:** integration tests run many transfers at the same time on a real PostgreSQL database.

## Getting started

You need Docker. Java 21 is only needed for development.

1. Copy `.env.example` to `.env`.
2. Set `POSTGRES_PASSWORD` and `JWT_SECRET`. You can create a secret with:

   ```bash
   openssl rand -base64 32
   ```

3. Start PostgreSQL, Redis and the app:

   ```bash
   docker compose --profile app up -d --build
   ```

   For development, run only PostgreSQL and Redis in Docker and the app with Maven:

   ```bash
   docker compose up -d
   ./mvnw spring-boot:run
   ```

The API runs at `http://localhost:8081`.
Open `http://localhost:8081/swagger-ui.html` to see and try every endpoint.

## API

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/auth/register` | Public | Create a user and an account |
| POST | `/auth/login` | Public | Get an access token (15 minutes) and a refresh token (7 days) |
| POST | `/auth/refresh` | Refresh token | Get a new access token |
| POST | `/auth/logout` | Refresh token | End this session |
| POST | `/auth/change-password` | Logged in | Change my password, end all sessions and get new tokens |
| GET | `/users/me` | Logged in | My profile |
| PUT | `/users/me` | Logged in | Update my full name |
| GET | `/accounts/me` | Logged in | My balance |
| GET | `/accounts/me/entries?page=0&size=20` | Logged in | My transaction history |
| POST | `/accounts/{id}/deposit` | Banker | Deposit money |
| POST | `/transfers` | Logged in | Transfer money |

Send the token in the `Authorization: Bearer <token>` header.

Example transfer. Use a new UUID for each transfer, and the same one when you retry:

```http
POST /transfers
Authorization: Bearer <token>
Idempotency-Key: 0b6f3d0e-5c1a-4e0b-9a57-2f3c8d1e7a44
Content-Type: application/json

{ "toAccountId": 2, "amount": 30000 }
```

## Run the tests

Docker must be running. The tests use a temporary database and Redis.

```bash
./mvnw test
```

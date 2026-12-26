# Simple Bank

[![CI](https://github.com/theanhtong/simplebank-springboot/actions/workflows/ci.yml/badge.svg)](https://github.com/theanhtong/simplebank-springboot/actions/workflows/ci.yml)

A small banking app: a REST API built with Java and Spring Boot, and a web app built with React.
Users can register, log in, check their balance, transfer money and view their history.

> **Note:** This is a personal learning project, not a real banking product.
> Please do not use it with real money or real user data.

| Log in | Balance and history | Transfer |
|---|---|---|
| ![Login page](docs/images/login.png) | ![Home page with balance and history](docs/images/home.png) | ![Transfer page](docs/images/transfer.png) |

## Features

- Register, verify the email with a link, and log in with JWT
- Stay logged in with a refresh token, and log out per device
- Login is locked for 15 minutes after 5 wrong passwords
- Reset a forgotten password with a link sent to the email
- Change the password, which logs out all other devices
- Update the profile
- Each user has one VND account
- Bankers can deposit money into an account
- Transfer money between accounts
- Transaction history with paging, showing who sent or received the money

## Tech stack

Java 21, Spring Boot 4, Spring Security, Spring Data JPA, PostgreSQL 17,
Redis, Flyway, Spring Mail, Swagger, Docker, JUnit 5, Testcontainers

Web app: React, TypeScript, Vite, Tailwind CSS

## Safe money transfers

- **All or nothing:** a transfer runs in one database transaction.
- **No lost updates:** account rows are locked before the balance is read.
- **No deadlocks:** the account with the lower ID is always locked first.
- **No double transfers:** a retry with the same `Idempotency-Key` header moves the money only once.
- **Tested:** integration tests run many transfers at the same time on a real PostgreSQL database.

## Emails

- **Fast API:** emails go to a Redis Streams queue and a background worker sends them.
- **Not lost:** a failed email is tried up to 5 times, also after the app restarts.
- **Safe links:** a link works once, for 15 minutes, and only its hash is stored.
- **No spam:** each IP can register 10 times and ask for 20 links per hour, and each email gets at most 5 links of each type.
- **No blocked names:** users who do not verify within 24 hours are deleted.
- **Any provider:** the app sends over SMTP, so changing the provider only needs new `MAIL_*` values in `.env`.
  For a provider without SMTP, write another class that implements `EmailSender`.

## Getting started

You need Docker. Java 21 and Node.js 22.12 or newer are only needed for development.

1. Copy `.env.example` to `.env`.
2. Set `POSTGRES_PASSWORD` and `JWT_SECRET`. You can create a secret with:

   ```bash
   openssl rand -base64 32
   ```

3. To have users to try, uncomment `SPRING_PROFILES_ACTIVE=demo`. See [Demo data](#demo-data).
4. Start everything:

   ```bash
   docker compose --profile app up -d --build
   ```

| Address | What |
|---|---|
| `http://localhost:3000` | Web app |
| `http://localhost:8081/swagger-ui.html` | Every endpoint of the API |
| `http://localhost:8025` | The emails. Mailpit catches them, so nothing is really sent |

### Development

Run only PostgreSQL, Redis and Mailpit in Docker:

```bash
docker compose up -d
./mvnw spring-boot:run
```

Then start the web app in another terminal:

```bash
cd web
npm install
npm run dev
```

The links in the emails then open plain pages of the API.
To open them in the web app, add `APP_BASE_URL=http://localhost:3000` to `.env` and restart the API.

## Demo data

Start the app with the `demo` profile to create users that are ready to log in,
with some money and history. It is safe to start it more than once.

```bash
./mvnw spring-boot:run "-Dspring-boot.run.profiles=demo"
```

If the app runs in Docker, add `SPRING_PROFILES_ACTIVE=demo` to `.env` before you start it.

| Username | Password | Role |
|---|---|---|
| `alice` | `password123` | Customer |
| `bob` | `password123` | Customer |
| `carol` | `password123` | Customer |
| `emma` | `password123` | Customer |
| `frank` | `password123` | Customer |
| `grace` | `password123` | Customer |
| `david` | `password123` | Banker, can deposit money |

Never use this profile in production, because everyone can read these passwords.

## Web app

The `web` folder has pages for every endpoint: register, log in, reset the password,
see the balance and history, transfer money, edit the profile, and deposit (bankers only).
In Docker, Nginx serves the files and sends `/api` requests to the API.

## Deploy

The production setup is ready, with HTTPS and real emails. See [docs/deploy.md](docs/deploy.md).

## API

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/auth/register` | Public | Create a user and send a link to the email |
| POST | `/auth/login` | Public | Get an access token (15 minutes) and a refresh token (7 days) |
| POST | `/auth/refresh` | Refresh token | Get a new access token |
| POST | `/auth/logout` | Refresh token | End this session |
| POST | `/auth/change-password` | Logged in | Change my password, end all sessions and get new tokens |
| GET | `/auth/verify-email?token=...` | Email link | Verify the email and create the account |
| POST | `/auth/resend-verification` | Public | Send a new link |
| POST | `/auth/forgot-password` | Public | Send a link to choose a new password |
| POST | `/auth/reset-password` | Email link | Set a new password and end all sessions |
| GET | `/users/me` | Logged in | My profile |
| PUT | `/users/me` | Logged in | Update my full name |
| GET | `/accounts/me` | Logged in | My balance |
| GET | `/accounts/me/entries?page=0&size=20` | Logged in | My transaction history |
| POST | `/accounts/{id}/deposit` | Banker | Deposit money |
| POST | `/transfers` | Logged in | Transfer money |

Send the token in the `Authorization: Bearer <token>` header.

Every error has the same format. `errors` is only there when some fields are invalid:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Some fields are invalid",
  "errors": { "password": ["size must be between 8 and 72"] }
}
```

Example transfer. Use a new UUID for each transfer, and the same one when you retry:

```http
POST /transfers
Authorization: Bearer <token>
Idempotency-Key: 0b6f3d0e-5c1a-4e0b-9a57-2f3c8d1e7a44
Content-Type: application/json

{ "toAccountId": 2, "amount": 30000 }
```

## Run the tests

API: Docker must be running. The tests use a temporary database and Redis.

```bash
./mvnw test
```

Web app: the tests use a fake API, so nothing else has to run.

```bash
cd web
npm test
```

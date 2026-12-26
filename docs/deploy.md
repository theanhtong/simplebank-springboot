# Deploy

One Linux server runs everything with Docker Compose:

```
Browser -> Caddy (HTTPS) -> Nginx (web app) -> API -> PostgreSQL, Redis
```

Only Caddy is open to the internet.

## What you need

- A Linux server with 2 GB of memory, Docker with the Compose plugin, and ports 80 and 443 open
- A domain with a DNS `A` record that points to the server
- An SMTP provider, for example [Resend](https://resend.com), where your domain is verified

## First time

1. Get the code on the server:

   ```bash
   git clone https://github.com/theanhtong/simplebank-springboot.git
   cd simplebank-springboot
   cp .env.prod.example .env
   chmod 600 .env
   ```

2. Fill in `.env`. Never reuse the secrets of your own computer. Create new ones:

   ```bash
   openssl rand -hex 24      # POSTGRES_PASSWORD
   openssl rand -base64 32   # JWT_SECRET
   ```

3. Start. Caddy gets the HTTPS certificate by itself:

   ```bash
   docker compose up -d --build
   ```

4. Open `https://your-domain`, register and check that the email arrives.

## Create a banker

There are no demo users on the server. Register a normal user and verify the email.
Then give it the role, and log in again:

```bash
docker compose exec postgres sh -c "psql -U \$POSTGRES_USER -d \$POSTGRES_DB -c \"update users set role = 'BANKER' where username = 'your_username'\""
```

## Update

Make a backup first. New database migrations run when the API starts.

```bash
git pull
docker compose up -d --build
```

## Backup

```bash
docker compose exec -T postgres sh -c 'pg_dump -Fc -U $POSTGRES_USER $POSTGRES_DB' > backup.dump
```

Copy the file to another computer. To go back to it, which replaces the current data:

```bash
docker compose stop app
docker compose exec -T postgres sh -c 'pg_restore --clean --if-exists -U $POSTGRES_USER -d $POSTGRES_DB' < backup.dump
docker compose start app
```

## Problems

```bash
docker compose ps
docker compose logs app     # API and emails
docker compose logs caddy   # HTTPS certificate
```

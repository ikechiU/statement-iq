# Deploying Statement IQ

Every push to `main` tests the code, runs both images behind the real Nginx site, and pushes them to GHCR.
Once `DEPLOY_ENABLED` is `true` it also starts them on the server, waits for `/api/health`, and rolls back if
it doesn't come up.

## One-time setup

### 1. Server

Create the folder, and check that nothing uses ports 8083 and 8093 (no output means they are free):

```bash
sudo mkdir -p /opt/apps/statementiq && sudo chown "$USER" /opt/apps/statementiq
```

```bash
ss -ltn | grep -E ':(8083|8093)\b'
```

If one is taken, change it in both `docker-compose.yml` and `nginx/statementiq.ikechi.dev.conf`.

**Database.** It is for the accounts planned next; until then nothing connects to it. Create it in the shared
Postgres 16 container, choosing your own password:

```bash
docker exec -it <postgres-container> psql -U postgres \
  -c "CREATE USER statementiq WITH PASSWORD '<strong password>';" \
  -c "CREATE DATABASE statementiq OWNER statementiq;"
```

**Settings.** Copy `.env.example` to `/opt/apps/statementiq/.env`, fill it in, and keep it private:

```bash
chmod 600 /opt/apps/statementiq/.env
```

| Setting | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<postgres-container>:5432/statementiq` |
| `SPRING_DATASOURCE_USERNAME` | `statementiq` |
| `SPRING_DATASOURCE_PASSWORD` | The password chosen above |

### 2. Nginx and Cloudflare

Copy `nginx/statementiq.ikechi.dev.conf` to the server, then:

```bash
sudo cp statementiq.ikechi.dev.conf /etc/nginx/sites-available/
sudo ln -s /etc/nginx/sites-available/statementiq.ikechi.dev.conf /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
```

In Cloudflare, add a proxied DNS record for `statementiq`, and a cache rule that bypasses `/api/*`.

### 3. GitHub

Under Settings → Secrets and variables → Actions, add the same four **secrets** as LendFlow: `SSH_HOST`,
`SSH_USER`, `SSH_KEY` and `SSH_KNOWN_HOSTS`. GitHub doesn't show saved values, so they have to be entered again.

After the first push has built the images, make both packages public (GitHub → Packages →
`statementiq-backend` and `statementiq-frontend` → Package settings → Change visibility), unless the server
is already logged in to GHCR with access to them.

### 4. Turn it on

Add the **variable** `DEPLOY_ENABLED` with the value `true`, then run the CI/CD workflow again (Actions →
CI/CD → Run workflow). This also starts the scheduled check of the live site.

## Operating

```bash
cd /opt/apps/statementiq
cat .current-tag .previous-tag     # what is running, what a rollback returns to
./deploy.sh --rollback             # manual rollback
docker compose logs -f backend
```

# Social network

Spring Boot microservices behind a Spring Cloud Gateway, with Postgres, Redis and Kafka.

| Module | Port (local) | What it does |
|---|---|---|
| `gateway` | 8080 | Single entry point. Checks access tokens, routes `/api/**` and `/ws`, rate-limits login |
| `userservice` | 8081 | Register/login (JWT), profiles, follows. Postgres schema `users` |
| `postservice` | 8082 | Posts, likes, comments, home feed (Redis). Postgres schema `posts` |
| `notificationservice` | 8083 | Notifications and direct messages, pushed live over STOMP WebSocket. Postgres schema `notify` |
| `common` | – | Shared Kafka event contracts, JWT security setup, error handling |
| `frontend` | 5173 (dev) / 3000 (docker) | React + Vite + Tailwind web app |

## Run locally

```bash
docker compose up -d                       # Postgres, Redis, Kafka
./gradlew :userservice:bootRun             # each in its own terminal
./gradlew :postservice:bootRun
./gradlew :notificationservice:bootRun
./gradlew :gateway:bootRun
cd frontend && npm install && npm run dev  # http://localhost:5173
```

Or everything in containers: `docker compose --profile apps up -d --build` → web app on http://localhost:3000, gateway on http://localhost:8080.

Tests:
- `./gradlew test` – integration tests with Testcontainers (needs Docker)
- `node scripts/e2e.mjs` – full flow against the running stack through the gateway: register, follow, post, feed, like, comment, notifications and DMs over WebSocket, refresh-token rotation

## API (through the gateway)

| Method & path | Auth | Notes |
|---|---|---|
| `POST /api/auth/register` | – | `{username, email, password, displayName?}` → access token + `refresh_token` cookie |
| `POST /api/auth/login` | – | `{login, password}`; `login` is a username or an email |
| `POST /api/auth/refresh` | cookie | Rotates the refresh token, returns a new access token |
| `POST /api/auth/logout` | cookie | Revokes the refresh token |
| `GET/PATCH /api/users/me` | Bearer | Own profile; PATCH `{displayName?, bio?, avatarUrl?}` |
| `GET /api/users/{username}` · `/api/users/id/{id}` | Bearer | Profile with follower counts |
| `GET /api/users/search?q=` | Bearer | Username prefix / display-name search |
| `POST/DELETE /api/users/{id}/follow` | Bearer | Follow / unfollow |
| `GET /api/users/{id}/followers` · `/following` | Bearer | Paged; pass `?cursor=` from `nextCursor` |

| `POST /api/posts` | Bearer | `{text, mediaUrls?}` (up to 4 image URLs) |
| `GET/DELETE /api/posts/{id}` | Bearer | Only the author can delete |
| `GET /api/posts/user/{userId}` | Bearer | A user's posts, paged |
| `POST/DELETE /api/posts/{id}/like` | Bearer | Like / unlike |
| `GET/POST /api/posts/{id}/comments` · `DELETE …/comments/{cid}` | Bearer | Replies, oldest first |
| `GET /api/feed` | Bearer | Home timeline: own posts + people you follow, newest first |
| `GET /api/notifications` · `/unread-count` · `POST /read` | Bearer | Follow / like / comment notifications |
| `POST /api/messages` | Bearer | `{recipientId, text}` – send a DM |
| `GET /api/messages/conversations` · `/conversations/{id}` · `POST …/{id}/read` | Bearer | Inbox, history, mark read |
| `WS /ws` (STOMP) | CONNECT header `Authorization: Bearer …` | Subscribe to `/user/queue/notifications` and `/user/queue/messages` |

Errors are returned as RFC 9457 problem details (`{status, title, detail}`).

## How the feed works

Fan-out on write: when someone posts, postservice (listening to `post.created`) pushes the post id into a Redis sorted set `feed:<userId>` for each follower, capped at 800 entries. Reading a feed is one Redis range query plus one batch load from Postgres. Following someone backfills their 50 latest posts; unfollowing removes them. postservice keeps its own copy of the follow graph and user display names, filled from userservice's Kafka events.

## Not done yet

- Image upload (posts and avatars take image URLs for now; next step is MinIO/S3 with presigned uploads)
- Metrics/tracing (Prometheus, OpenTelemetry) and CI
- Fan-out on read for accounts with very many followers

## Auth model

- userservice signs **access tokens** (RS256 JWT, 15 min, `sub` = user id) and publishes its public key at `/.well-known/jwks.json`. The gateway and every service verify tokens with it.
- **Refresh tokens** are random, stored hashed in Redis for 30 days, single-use, and sent only as an httpOnly `refresh_token` cookie on `/api/auth`.
- Locally, userservice generates a temporary signing key at startup (tokens stop working after a restart). In Kubernetes all replicas share a key from the `social-jwt` Secret:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
openssl rsa -in private.pem -pubout -out public.pem
kubectl -n social create secret generic social-jwt --from-file=private.pem --from-file=public.pem
```

## Kafka events

Defined in `common/src/main/java/com/example/common/events`. One event type per topic, JSON payload, sent after the database transaction commits.

`user.registered`, `user.updated`, `user.followed`, `user.unfollowed` (userservice) · `post.created`, `post.deleted`, `post.liked`, `comment.created` (postservice)

## Kubernetes

```bash
kubectl apply -f k8s/                       # namespace, RBAC, config, infra
kubectl apply -f userservice/k8s/ -f postservice/k8s/ -f notificationservice/k8s/ -f gateway/k8s/ -f frontend/k8s/
```

Service images are built from the repo root, e.g. `docker build -f userservice/Dockerfile -t userservice:0.0.1-SNAPSHOT .`; the frontend with `docker build -t frontend:0.0.1-SNAPSHOT frontend`. `frontend/k8s` includes an Ingress (needs an ingress controller).

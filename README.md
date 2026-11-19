# Bingo: Multiplayer Android Game & Backend

Multiplayer number-and-line Bingo game built with Kotlin, Jetpack Compose (MVVM), pure Kotlin game engine, and Ktor backend with PostgreSQL and WebSockets for Northflank deployment.

---

## 🏗️ Project Architecture

```
Bingo/
├── app/                  # Android Application (Jetpack Compose, MVVM)
├── game-engine/          # Pure Kotlin Game Engine (Zero Android/Network dependencies)
├── backend/              # Ktor Server (PostgreSQL, REST, WebSockets, Flyway migrations)
├── Dockerfile            # Multi-stage Docker build for Northflank deployment
├── build.gradle.kts      # Top-level Gradle configuration
└── settings.gradle.kts   # Gradle settings module inclusions
```

---

## 🚀 Getting Started

### 1. Running Unit Tests

To execute tests across all modules (Game Engine, Android App, and Backend):

```bash
./gradlew :game-engine:test :app:testDebugUnitTest :backend:test
```

### 2. Running Local Ktor Backend Server

Start the Ktor backend locally (uses in-memory H2 PostgreSQL mode by default if `DATABASE_URL` is not set):

```bash
./gradlew :backend:run
```

The server will start on `http://0.0.0.0:8080`.
- Health Check: `GET http://localhost:8080/health`
- Create Room: `POST http://localhost:8080/api/rooms`
- Realtime WebSockets: `ws://localhost:8080/ws/rooms/{code}?playerId={id}`

---

## ☁️ Northflank Deployment

1. **Service Type**: Web Service (Persistent Service).
2. **Build Method**: Dockerfile.
3. **Environment Variables**:
   - `PORT`: `8080` (or dynamically assigned by Northflank)
   - `DATABASE_URL`: PostgreSQL connection string (`jdbc:postgresql://<host>:<port>/<dbname>`)
   - `POSTGRES_USER`: Database username
   - `POSTGRES_PASSWORD`: Database password
4. **Health Check Endpoint**: `/health` (HTTP Port 8080)

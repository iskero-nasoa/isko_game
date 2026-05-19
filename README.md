# GameArena

A gaming tournament management system built with Spring Boot, featuring bracket generation, real-time Tic-Tac-Toe over WebSocket, leaderboard, and player profiles.

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.2 |
| Build | Maven |
| Security | Spring Security 6 — session-based auth, BCrypt, method-level `@PreAuthorize` |
| Persistence | Spring Data MongoDB |
| Database | MongoDB |
| Templates | Thymeleaf + thymeleaf-extras-springsecurity6 |
| Real-time | Spring WebSocket (STOMP over SockJS) |
| Utilities | Lombok, Spring Validation |

## How to Run

### Prerequisites

- Java 17+
- Maven 3.8+
- MongoDB 6+

### Database Setup

No setup required. MongoDB creates the `gamearena` database automatically on first write.

Make sure MongoDB is running locally on the default port:

```bash
mongod --dbpath /data/db
# or via Homebrew:
brew services start mongodb-community
```

### Run the Application

```bash
cd GameArena
mvn spring-boot:run
```

The app starts on **http://localhost:8080**. On first run MongoDB collections are created automatically and the following accounts are seeded:

| Username | Password | Role |
|----------|----------|------|
| `admin` | `admin123` | ADMIN |
| `organizer` | `org123` | ORGANIZER |
| `player1` | `pass123` | PLAYER |
| `player2` | `pass123` | PLAYER |
| `player3` | `pass123` | PLAYER |
| `player4` | `pass123` | PLAYER |

### Build a JAR

```bash
mvn clean package
java -jar target/GameArena-0.0.1-SNAPSHOT.jar
```

## Testing

### Run Tests

The project requires **Java 23** (Temurin 23.0.2 recommended) because Lombok 1.18.36 supports up to Java 23. Run with:

```bash
JAVA_HOME=/Users/iskender/Library/Java/JavaVirtualMachines/temurin-23.0.2/Contents/Home mvn test
```

Or if your `JAVA_HOME` already points to Java 17–23:

```bash
mvn test
```

### Test Suite Overview

| Class | Type | Count | What it covers |
|-------|------|-------|----------------|
| `UserServiceTest` | Unit (Mockito) | 5 | register, duplicate checks, findByUsername |
| `TournamentServiceTest` | Unit (Mockito) | 12 | create, open-registration, register, bracket generation, match results, advancement |
| `GameServiceTest` | Unit (Mockito) | 10 | startGame, makeMove, wrong-turn, occupied-cell, win detection (row/col/diag), draw |
| `AuthIntegrationTest` | Integration (MockMvc + embedded MongoDB) | 11 | public pages, registration, login, dashboard access control, admin restriction |
| `TournamentIntegrationTest` | Integration (MockMvc + embedded MongoDB) | 5 | full lifecycle: create → open → register × 2 → bracket, duplicate registration |
| `GameArenaApplicationTests` | Context smoke test | 1 | Spring context loads with embedded MongoDB |

**Total: 44 tests**

### Test Infrastructure

- **Embedded MongoDB** via `de.flapdoodle.embed.mongo.spring31x` — no real MongoDB instance needed for tests. Flapdoodle auto-starts and overrides the connection.
- **`DataInitializer`** seeds 6 accounts on context start; integration tests use seeded `organizer`, `player1`, `player2` etc.
- **Mockito subclass mock maker** (`src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`) — required for Java 21+ compatibility with Mockito's class instrumentation.

## Route Reference

### Auth

| Route | Method | Access | Description |
|-------|--------|--------|-------------|
| `/register` | GET / POST | Public | Registration form + account creation |
| `/login` | GET / POST | Public | Login form + Spring Security processing |
| `/logout` | POST | Auth | Invalidates session → `/login?logout=true` |
| `/dashboard` | GET | Auth | Stats summary, upcoming matches, my tournaments |

### Players

| Route | Method | Access | Description |
|-------|--------|--------|-------------|
| `/leaderboard` | GET | Auth | All players ranked by rating with W/L/D |
| `/profile` | GET | Auth | Redirect to `/users/{currentUserId}` |
| `/users/{id}` | GET | Auth | Player profile: stats, recent matches, tournaments |

### Tournaments

| Route | Method | Access | Description |
|-------|--------|--------|-------------|
| `/tournaments` | GET | Auth | List all tournaments; filter by `?status=` |
| `/tournaments/new` | GET | ORGANIZER / ADMIN | Create tournament form |
| `/tournaments` | POST | ORGANIZER / ADMIN | Submit new tournament (starts as DRAFT) |
| `/tournaments/{id}` | GET | Auth | Tournament detail + participant list + bracket |
| `/tournaments/{id}/register` | POST | Auth | Current user registers for tournament |
| `/tournaments/{id}/open-registration` | POST | Organizer / ADMIN | Moves status DRAFT → REGISTRATION_OPEN |
| `/tournaments/{id}/generate-bracket` | POST | Organizer / ADMIN | Shuffle participants → Round 1 matches; sets IN_PROGRESS |
| `/tournaments/{id}/cancel` | POST | Organizer / ADMIN | Cancels tournament |

### Matches

| Route | Method | Access | Description |
|-------|--------|--------|-------------|
| `/matches/{id}` | GET | Auth | Match detail: players, scores, winner, submit-result form |
| `/matches/{id}/result` | POST | Organizer / ADMIN | Submit scoreA / scoreB; updates PlayerStats ±25 rating |
| `/matches/{matchId}/play` | GET | PlayerA or PlayerB | Open real-time Tic-Tac-Toe board (internal tournaments only) |

### Mini-Game (WebSocket)

| Endpoint | Protocol | Description |
|----------|----------|-------------|
| `/ws/game` | WebSocket (SockJS) | STOMP connection endpoint |
| `/app/game/move` | STOMP publish | Send `{sessionId, position}` to make a move |
| `/topic/game/{sessionId}` | STOMP subscribe | Receive `GameStateDto` after every move |
| `/api/game/{sessionId}/state` | GET (REST/JSON) | Fetch current board state on page load |

### Admin

| Route | Method | Access | Description |
|-------|--------|--------|-------------|
| `/admin` or `/admin/panel` | GET | ADMIN | Panel: all users + all tournaments |
| `/admin/users` | GET | ADMIN | User list only |
| `/admin/promote/{userId}?role=` | POST | ADMIN | Set user role (ORGANIZER or ADMIN) |
| `/admin/cancel-tournament/{id}` | POST | ADMIN | Force-cancel any tournament |

## Project Structure

```
GameArena/
├── pom.xml
└── src/
    └── main/
        ├── java/com/gamearena/
        │   ├── GameArenaApplication.java
        │   ├── config/
        │   │   ├── DataInitializer.java             # Seeds 6 accounts on startup
        │   │   ├── JpaAuditingConfig.java            # Enables @CreatedDate
        │   │   ├── SecurityConfig.java               # DaoAuthProvider, BCrypt, @EnableMethodSecurity
        │   │   └── WebSocketConfig.java              # STOMP /ws/game + /topic broker
        │   ├── model/
        │   │   ├── enums/
        │   │   │   ├── GameSessionStatus.java        # WAITING, ACTIVE, FINISHED
        │   │   │   ├── MatchStatus.java              # SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED
        │   │   │   ├── Role.java                     # PLAYER, ORGANIZER, ADMIN
        │   │   │   ├── TournamentFormat.java         # SINGLE_ELIMINATION, DOUBLE_ELIMINATION, ROUND_ROBIN
        │   │   │   └── TournamentStatus.java         # DRAFT → REGISTRATION_OPEN → IN_PROGRESS → COMPLETED
        │   │   ├── GameSession.java
        │   │   ├── Match.java                        # playerB nullable (bye support)
        │   │   ├── Participation.java
        │   │   ├── PlayerStats.java
        │   │   ├── Team.java
        │   │   ├── Tournament.java
        │   │   └── User.java
        │   ├── repository/                           # MongoRepository per entity (7 interfaces)
        │   ├── service/
        │   │   ├── CustomUserDetailsService.java     # Spring Security UserDetailsService
        │   │   ├── GameService.java                  # startGame, makeMove, win detection
        │   │   ├── TournamentService.java            # Full tournament lifecycle + bracket + results
        │   │   └── UserService.java                  # register(), promoteToRole(), findAll()
        │   ├── controller/
        │   │   ├── AdminController.java              # /admin panel, promote, cancel-tournament
        │   │   ├── AuthController.java               # /register, /login
        │   │   ├── DashboardController.java          # /dashboard with stats + my tournaments
        │   │   ├── GameController.java               # /matches/{id}/play, /api/game/{id}/state
        │   │   ├── GameWebSocketController.java      # @MessageMapping /game/move
        │   │   ├── LeaderboardController.java        # /leaderboard
        │   │   ├── MatchController.java              # /matches/{id}, /matches/{id}/result
        │   │   ├── ProfileController.java            # /profile, /users/{id}
        │   │   └── TournamentController.java         # /tournaments and sub-routes
        │   └── dto/
        │       ├── GameMoveDto.java                  # sessionId + position (0-8); STOMP payload
        │       └── GameStateDto.java                 # board, turn, status, winner, winningCells
        └── resources/
            ├── application.properties
            └── templates/
                ├── layout.html                       # Dark navy layout, Bootstrap 5 CDN, #2E75B6 accent
                ├── login.html
                ├── register.html
                ├── dashboard.html                    # Stats, upcoming matches, my tournaments
                ├── leaderboard.html                  # Gold/silver/bronze ranking table
                ├── admin/
                │   ├── panel.html                   # User + tournament management
                │   └── users.html                   # User list only
                ├── game/
                │   └── play.html                    # Real-time Tic-Tac-Toe board (SockJS + STOMP)
                ├── matches/
                │   └── view.html                    # Match detail, scores, submit-result, Play Now
                ├── tournaments/
                │   ├── list.html                    # Cards with status badges + filter pills
                │   ├── create.html                  # Create form with validation
                │   └── view.html                    # Detail, participants, bracket by round
                └── users/
                    └── profile.html                 # Player card, stats, match history, tournaments
```

## Key Design Decisions

- **Session-based auth**: JSESSIONID cookie; `DaoAuthenticationProvider` + BCrypt. `@EnableMethodSecurity` enables `@PreAuthorize` on controller methods.
- **Role guards**: URL rule (`/admin/**` → `ADMIN`) + method-level `@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")` on create-tournament endpoints.
- **Tournament lifecycle**: DRAFT → REGISTRATION_OPEN → IN_PROGRESS → COMPLETED. Cancellation allowed at any non-completed state.
- **Registration guards**: three checks — status must be REGISTRATION_OPEN, user not already registered, slot capacity not exceeded.
- **Organizer OR admin**: `assertOrganizer()` in `TournamentService` allows ADMIN to perform organizer actions on any tournament.
- **DataInitializer**: `ApplicationRunner` bean seeds 6 test accounts on startup, each guarded by `existsByUsername`.
- **Thymeleaf layout**: parametrized fragment — `layout(pageTitle, content, headExtras, pageScripts)`. Child pages select their content blocks with `~{:: #elementId}`.
- **MongoDB Auditing**: `@EnableMongoAuditing` + `@CreatedDate` on `User.createdAt`, `Participation.registeredAt`, etc. IDs are MongoDB ObjectId strings.
- **`@DBRef` relationships**: All inter-document references use `@DBRef` so Java object graph navigation (`match.getPlayerA().getUsername()`) works unchanged — no template changes required.
- **Auto index creation**: `spring.data.mongodb.auto-index-creation=true` activates `@Indexed(unique=true)` on username/email fields.
- **Bracket generation**: `generateBracket()` shuffles participants and creates Match pairs. Odd player gets a bye (auto-advanced, Match saved as COMPLETED immediately). Round-robin creates n*(n-1)/2 matches.
- **Match result + rating**: `applyMatchResult()` sets scores, determines winner, updates `PlayerStats` (wins/losses/draws, rating ±25 clamped at 0). SINGLE_ELIMINATION advances winners to the next round; ROUND_ROBIN marks complete when all matches done.
- **Nullable `playerB`**: `Match.playerB` is nullable to support bye matches. Templates guard with `th:if="${match.playerB != null}"`.
- **Tic-Tac-Toe flow**: `GET /matches/{id}/play` validates the user is playerA or playerB in an internal tournament, calls `GameService.startGame()` (idempotent), then renders `game/play.html` with Thymeleaf-injected `sessionId`.
- **WebSocket game loop**: Page subscribes to `/topic/game/{sessionId}` and calls REST state on load. Cell clicks send `{sessionId, position}` to `/app/game/move`. Server validates, detects win/draw, broadcasts `GameStateDto` to all subscribers.
- **Win detection**: 8 patterns checked after every move (3 rows, 3 cols, 2 diagonals). Returns `winningCells[3]` to client for gold-glow highlighting. Draw detected when no `-` remains.
- **Game → tournament pipeline**: When a game finishes, `GameService` calls `TournamentService.recordMatchResult()` (no organizer check) which sets scores, updates stats, and triggers bracket advancement.
- **CSRF + WebSocket**: SockJS polling paths (`/ws/game/**`) are exempted from CSRF token checks; STOMP session is still protected by Spring Security authentication.
- **Color scheme**: Dark background (#0f1117), navy navbar (#1F4E79), accent #2E75B6 throughout. CSS custom properties defined in layout.html cascade to all pages.
- **Leaderboard**: Ordered by `PlayerStats.rating DESC`. Top 3 highlighted gold/silver/bronze. Win rate calculated server-side and in-template with zero-division guard.
- **Profile page**: Shows player card, stats grid, last 10 completed matches (with W/L/D result, opponent link, score), and all tournament participations.
- **Admin panel**: Single page (`/admin`) for user role management (→ORGANIZER, →ADMIN) and force-cancelling any tournament. Role is passed as `?role=` query param.

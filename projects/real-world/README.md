# Real-World Scala Projects

Three complete, production-ready Scala applications demonstrating modern functional programming, concurrent systems, and practical tooling.

## Projects Overview

### 1. Blog Engine (blog-engine/)

A full-featured blogging platform with authentication, markdown support, and RESTful API.

**Tech Stack:**
- Http4s (HTTP server)
- Slick (ORM)
- Circe (JSON)
- ScalaTags (HTML templates)
- CommonMark (Markdown)
- Cats Effect (FP)

**Features:**
- Session-based authentication with BCrypt
- Blog post CRUD with Markdown rendering
- Comments system
- RESTful JSON API
- Server-side rendered HTML
- SQLite persistence

**Run:**
```bash
cd blog-engine
sbt run
# Visit http://localhost:8080
```

---

### 2. Chat Application (chat-application/)

Real-time WebSocket chat with multiple rooms, user presence, and message history.

**Tech Stack:**
- Akka HTTP (WebSocket server)
- Akka Actors (room management)
- Akka Streams (concurrent connections)
- Slick (message history)
- Circe (JSON)

**Features:**
- WebSocket-based real-time messaging
- Multiple chat rooms with actors
- User presence tracking
- Private messaging
- Message history persistence
- Scalable concurrent architecture

**Run:**
```bash
cd chat-application
sbt run
# Visit http://localhost:8080
```

---

### 3. Package Manager (package-manager/)

Functional dependency management tool with semantic versioning and resolution.

**Tech Stack:**
- Cats & Cats Effect (functional programming)
- Decline (CLI)
- Circe (JSON/YAML)
- Semantic versioning

**Features:**
- Semantic version parsing and comparison
- Dependency resolution algorithm
- Version constraint support (=, >, <, ~, ^)
- Lock file generation
- CLI interface
- Conflict detection

**Run:**
```bash
cd package-manager
sbt "run init"
sbt "run add cats-core --version ^2.9.0"
sbt "run install"
sbt "run tree"
```

**Build executable:**
```bash
sbt assembly
java -jar target/scala-2.13/pkgman.jar --help
```

---

## Common Features

All projects demonstrate:

✅ **Functional Programming** - Cats, Cats Effect, pure functions
✅ **Type Safety** - Leveraging Scala's type system
✅ **Error Handling** - Either, Option, IO error handling
✅ **Immutability** - Immutable data structures
✅ **Concurrency** - Safe concurrent programming
✅ **Production Ready** - Complete error handling, logging, documentation

## Project Structure

```
real-world/
├── blog-engine/          # Blogging platform
│   ├── build.sbt
│   ├── README.md
│   └── src/main/scala/
│       ├── Main.scala
│       ├── models/
│       ├── routes/
│       ├── services/
│       └── views/
│
├── chat-application/     # WebSocket chat
│   ├── build.sbt
│   ├── README.md
│   └── src/main/scala/
│       ├── Server.scala
│       ├── actors/
│       ├── models/
│       └── services/
│
└── package-manager/      # Dependency tool
    ├── build.sbt
    ├── README.md
    └── src/main/scala/
        ├── Main.scala
        ├── cli/
        ├── models/
        ├── resolvers/
        └── services/
```

## Prerequisites

- **Java**: 11 or higher
- **SBT**: 1.9.7 or higher
- **Scala**: 2.13.12 (managed by SBT)

## Quick Start

### Run All Projects

```bash
# Terminal 1 - Blog Engine
cd blog-engine && sbt run

# Terminal 2 - Chat Application  
cd chat-application && sbt run

# Terminal 3 - Package Manager
cd package-manager && sbt "run --help"
```

### Development Mode

```bash
# Auto-reload on code changes
cd <project>
sbt
~reStart
```

## Learning Resources

### Blog Engine
- Http4s routing and middleware
- Slick ORM and database management
- Authentication and sessions
- HTML templating with ScalaTags
- Markdown rendering

### Chat Application
- Akka HTTP WebSocket handling
- Akka Typed Actors for state management
- Akka Streams for backpressure
- Real-time message broadcasting
- Actor supervision and lifecycle

### Package Manager
- Functional dependency resolution
- Semantic versioning algorithms
- CLI development with Decline
- YAML/JSON parsing with Circe
- Cats Effect for pure functional I/O

## Architecture Patterns

### Blog Engine: HTTP Server + ORM
```
HTTP Request → Routes → Services → Database → Response
```

### Chat Application: Actor-based
```
WebSocket → RoomManager Actor → ChatRoom Actors → Broadcast
```

### Package Manager: Pure Functional
```
CLI → CommandHandler → Resolver → Registry → Lock File
```

## Testing

Each project includes test infrastructure:

```bash
cd <project>
sbt test
```

## Building for Production

### Blog Engine & Chat Application
```bash
sbt stage
./target/universal/stage/bin/<app-name>
```

### Package Manager
```bash
sbt assembly
java -jar target/scala-2.13/pkgman.jar
```

## API Examples

### Blog Engine API
```bash
# List posts
curl http://localhost:8080/api/posts

# Get post
curl http://localhost:8080/api/posts/my-post-slug
```

### Chat Application API
```bash
# List rooms
curl http://localhost:8080/api/rooms

# Create room
curl -X POST http://localhost:8080/api/rooms \
  -H "Content-Type: application/json" \
  -d '{"name":"Gaming","description":"Game talk"}'
```

### Package Manager CLI
```bash
# Initialize project
pkgman init

# Add dependency
pkgman add cats-core --version "^2.9.0"

# Install all
pkgman install

# Show tree
pkgman tree
```

## Code Quality

All projects follow best practices:

- ✅ Functional programming style
- ✅ Immutable data structures
- ✅ Pure functions (side effects in IO)
- ✅ Comprehensive error handling
- ✅ Type-safe database queries
- ✅ Structured logging
- ✅ Configuration management
- ✅ Documentation

## Performance

### Blog Engine
- Non-blocking HTTP with Http4s
- Connection pooling with HikariCP
- Efficient database queries with Slick

### Chat Application
- Non-blocking WebSocket connections
- Actor-based concurrency
- Backpressure with Akka Streams
- Handles 1000+ concurrent connections

### Package Manager
- Efficient dependency resolution
- In-memory caching
- Pure functional algorithms

## Security

### Blog Engine
- BCrypt password hashing
- HTTP-only session cookies
- SQL injection protection (Slick)
- Input validation

### Chat Application
- WebSocket message validation
- Rate limiting ready
- Message sanitization

### Package Manager
- Version constraint validation
- Circular dependency detection
- Lock file integrity

## Deployment

### Blog Engine
```bash
# Production build
sbt stage

# Run with production config
./target/universal/stage/bin/blog-engine \
  -Dconfig.file=production.conf
```

### Chat Application
```bash
# Build and run
sbt stage
./target/universal/stage/bin/chat-application
```

### Package Manager
```bash
# Create standalone JAR
sbt assembly

# Install globally
sudo cp target/scala-2.13/pkgman.jar /usr/local/bin/
```

## Monitoring

All projects use structured logging:

```bash
# View logs
tail -f logs/application.log

# Filter by level
grep ERROR logs/application.log
```

## Contributing

Each project is self-contained and extensible:

1. Fork and clone
2. Create feature branch
3. Implement changes
4. Add tests
5. Submit PR

## License

MIT License - free for personal and commercial use

## Support

For issues or questions, see individual project READMEs:
- `blog-engine/README.md`
- `chat-application/README.md`
- `package-manager/README.md`

---

**Built with ❤️ using Scala and the Typelevel ecosystem**

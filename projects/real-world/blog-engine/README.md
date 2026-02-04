# Blog Engine

A full-featured blogging platform built with Scala, Http4s, Slick, and functional programming principles.

## Features

- **User Authentication**: Session-based authentication with bcrypt password hashing
- **Blog Management**: Full CRUD operations for blog posts
- **Markdown Support**: Write posts in Markdown with CommonMark rendering
- **Comments System**: Nested comments on blog posts
- **Admin Panel**: Administrative features for user management
- **RESTful API**: JSON API with Circe for programmatic access
- **HTML Templates**: Server-side rendered HTML using ScalaTags
- **SQLite Database**: Persistent storage with Slick ORM

## Tech Stack

- **Scala 2.13.12**
- **Http4s 0.23.23** - HTTP server and routing
- **Slick 3.4.1** - Database ORM
- **Circe 0.14.6** - JSON encoding/decoding
- **Cats Effect 3.5.2** - Functional effects
- **ScalaTags 0.12.0** - HTML templating
- **CommonMark 0.21.0** - Markdown rendering
- **BCrypt 4.3.0** - Password hashing

## Project Structure

```
blog-engine/
├── build.sbt
├── project/
│   ├── build.properties
│   └── plugins.sbt
└── src/main/
    ├── scala/
    │   ├── Main.scala              # Application entry point
    │   ├── models/
    │   │   ├── Models.scala        # Domain models
    │   │   └── Database.scala      # Slick table definitions
    │   ├── services/
    │   │   ├── AuthService.scala   # User & session management
    │   │   ├── PostService.scala   # Blog post operations
    │   │   └── CommentService.scala # Comment operations
    │   ├── routes/
    │   │   └── BlogRoutes.scala    # HTTP routes
    │   └── views/
    │       └── Templates.scala     # HTML templates
    └── resources/
        ├── application.conf        # Database configuration
        └── logback.xml            # Logging configuration
```

## Getting Started

### Prerequisites

- Java 11 or higher
- SBT 1.9.7 or higher

### Running the Application

1. Clone and navigate to the project:
```bash
cd blog-engine
```

2. Run the application:
```bash
sbt run
```

3. The server will start on `http://localhost:8080`

### Using SBT Interactive Mode

For faster development iterations:
```bash
sbt
~reStart  # Auto-restart on code changes
```

## API Endpoints

### Web Routes

- `GET /` - Homepage with recent posts
- `GET /posts/:slug` - View single post
- `GET /login` - Login page
- `POST /login` - Authenticate user
- `GET /register` - Registration page
- `POST /register` - Create new user
- `GET /logout` - Logout
- `GET /posts/new` - New post form (authenticated)
- `POST /posts` - Create post (authenticated)
- `POST /posts/:slug/comments` - Add comment (authenticated)

### REST API

- `GET /api/posts` - List all posts (JSON)
- `GET /api/posts/:slug` - Get post by slug (JSON)
- `POST /api/posts` - Create post (JSON, authenticated)
- `GET /api/posts/:id/comments` - Get post comments (JSON)

### API Example

```bash
# List posts
curl http://localhost:8080/api/posts

# Get specific post
curl http://localhost:8080/api/posts/my-first-post

# Create post (requires session cookie)
curl -X POST http://localhost:8080/api/posts \
  -H "Content-Type: application/json" \
  -d '{
    "title": "My Post",
    "content": "# Hello\n\nThis is **markdown**!",
    "published": true
  }'
```

## Database Schema

The application uses SQLite with the following tables:

- **users** - User accounts
- **sessions** - Active user sessions
- **posts** - Blog posts
- **comments** - Post comments

The database is automatically created on first run.

## Features in Detail

### Markdown Support

Posts are written in Markdown and automatically converted to HTML using CommonMark. Supports:
- Headers, lists, code blocks
- Links and images
- Bold, italic, strikethrough
- Block quotes

### Authentication

- Session-based authentication with secure cookies
- BCrypt password hashing
- 7-day session expiration
- Automatic session cleanup

### Comments

- Threaded comments on posts
- Author attribution
- Timestamp display
- Delete own comments

## Configuration

Edit `src/main/resources/application.conf` to configure:
- Database connection
- Connection pool settings

## Development

### Building

```bash
sbt compile
```

### Testing

```bash
sbt test
```

### Creating an Assembly

```bash
sbt assembly
```

## Production Deployment

1. Build the application:
```bash
sbt stage
```

2. Run the generated script:
```bash
./target/universal/stage/bin/blog-engine
```

3. Configure environment variables as needed
4. Use a reverse proxy (nginx) for production traffic
5. Enable HTTPS with SSL certificates

## Security Considerations

- Passwords are hashed with BCrypt (cost factor 10)
- Session cookies are HTTP-only
- SQL injection protected by Slick parameterized queries
- Input validation on all forms
- CSRF protection recommended for production

## License

MIT License - feel free to use for personal or commercial projects.

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Submit a pull request

## Author

Built with ❤️ using functional Scala

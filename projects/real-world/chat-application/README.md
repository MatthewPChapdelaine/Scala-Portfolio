# Chat Application

A real-time WebSocket-based chat application built with Scala, Akka HTTP, Akka Actors, and functional programming principles.

## Features

- **Real-time Communication**: WebSocket-based instant messaging
- **Multiple Chat Rooms**: Create and join different chat rooms
- **User Presence**: See who's online in each room
- **Message History**: Persistent message storage with SQLite
- **Private Messaging**: Send direct messages to specific users
- **Concurrent Connections**: Handle multiple simultaneous connections with Akka Streams
- **Actor-based Architecture**: Scalable room management using Akka Typed Actors
- **Modern Web UI**: Responsive HTML5/CSS3/JavaScript client

## Tech Stack

- **Scala 2.13.12**
- **Akka HTTP 10.5.3** - HTTP server and WebSocket support
- **Akka Actors 2.8.5** - Actor system for room management
- **Akka Streams 2.8.5** - Reactive stream processing
- **Slick 3.4.1** - Database ORM
- **Circe 0.14.6** - JSON encoding/decoding
- **SQLite** - Message persistence

## Project Structure

```
chat-application/
├── build.sbt
├── project/
│   ├── build.properties
│   └── plugins.sbt
└── src/main/
    ├── scala/
    │   ├── Server.scala            # Main server and HTTP routes
    │   ├── actors/
    │   │   ├── ChatRoom.scala      # Individual chat room actor
    │   │   └── RoomManager.scala   # Room management actor
    │   ├── models/
    │   │   ├── Models.scala        # Domain models & WebSocket protocol
    │   │   └── Database.scala      # Slick table definitions
    │   └── services/
    │       └── ChatService.scala   # WebSocket flow & repositories
    └── resources/
        ├── client.html             # Web client UI
        └── application.conf        # Database configuration
```

## Getting Started

### Prerequisites

- Java 11 or higher
- SBT 1.9.7 or higher

### Running the Application

1. Navigate to the project:
```bash
cd chat-application
```

2. Run the server:
```bash
sbt run
```

3. Open your browser to `http://localhost:8080`

4. Enter a username and start chatting!

### Using SBT Interactive Mode

For development with auto-reload:
```bash
sbt
~reStart
```

## Architecture

### Actor System

The application uses Akka Typed Actors for managing chat rooms:

**RoomManager Actor**: 
- Creates and manages chat rooms
- Routes messages to appropriate rooms
- Tracks user counts per room

**ChatRoom Actor**:
- Manages users in a specific room
- Broadcasts messages to all participants
- Handles user join/leave events

### WebSocket Protocol

The WebSocket communication uses JSON messages:

#### Client to Server

```json
// Join a room
{"type": "join", "roomId": 1}

// Send message
{"type": "message", "roomId": 1, "content": "Hello!"}

// Private message
{"type": "private", "recipient": "username", "content": "Hi"}

// List rooms
{"type": "listRooms"}
```

#### Server to Client

```json
// Chat message
{"type": "message", "username": "alice", "content": "Hello!", "timestamp": 1234567890}

// User joined
{"type": "userJoined", "username": "bob", "roomId": 1}

// User left
{"type": "userLeft", "username": "bob", "roomId": 1}

// Error
{"type": "error", "message": "Invalid room"}
```

## API Endpoints

### HTTP Routes

- `GET /` - Serve web client
- `GET /ws?username={name}` - WebSocket endpoint

### REST API

- `GET /api/rooms` - List all chat rooms
- `POST /api/rooms` - Create new room
- `GET /api/rooms/:id/history` - Get room message history

### API Examples

```bash
# List rooms
curl http://localhost:8080/api/rooms

# Create room
curl -X POST http://localhost:8080/api/rooms \
  -H "Content-Type: application/json" \
  -d '{"name": "Gaming", "description": "Gaming discussion"}'

# Get room history
curl http://localhost:8080/api/rooms/1/history
```

## Database Schema

SQLite database with three tables:

- **users** - User accounts and online status
- **rooms** - Chat room definitions
- **messages** - Message history

Database is auto-created on first run.

## Features in Detail

### Multiple Rooms

The application comes with three default rooms:
- **General** - General discussion
- **Random** - Off-topic chat
- **Tech** - Technology discussion

Users can create additional rooms via the API.

### Real-time Updates

- Instant message delivery using WebSockets
- Live user join/leave notifications
- Room user count updates

### Message History

- All messages persisted to SQLite
- Load recent messages when joining a room
- Support for private message history

### Concurrent Connections

- Handle hundreds of simultaneous connections
- Akka Streams for backpressure management
- Non-blocking I/O throughout

## WebSocket Testing

Using `wscat`:

```bash
# Install wscat
npm install -g wscat

# Connect to chat
wscat -c "ws://localhost:8080/ws?username=testuser"

# Send messages
{"type":"join","roomId":1}
{"type":"message","roomId":1,"content":"Hello everyone!"}
```

## Configuration

Edit `src/main/resources/application.conf`:

```hocon
sqlite {
  db {
    url = "jdbc:sqlite:chat.db"
  }
}
```

## Development

### Building

```bash
sbt compile
```

### Testing

```bash
sbt test
```

### Assembly

```bash
sbt assembly
```

## Production Deployment

1. Build the application:
```bash
sbt stage
```

2. Run:
```bash
./target/universal/stage/bin/chat-application
```

3. Deployment recommendations:
   - Use nginx as reverse proxy
   - Enable WebSocket proxying
   - Configure SSL/TLS certificates
   - Set up monitoring and logging
   - Use systemd for process management

## Scaling Considerations

- **Horizontal Scaling**: Use Akka Cluster for multi-node deployment
- **Database**: Migrate to PostgreSQL for production
- **Message Queue**: Add Redis for pub/sub across nodes
- **Load Balancing**: Sticky sessions for WebSocket connections

## Security

- Sanitize user input to prevent XSS
- Rate limiting for message sending
- Authentication recommended for production
- Validate all WebSocket messages
- Use HTTPS/WSS in production

## Performance

- Non-blocking async I/O
- Efficient actor-based concurrency
- Streaming message processing
- Configurable buffer sizes
- Connection pooling for database

## Troubleshooting

**WebSocket Connection Failed**
- Check firewall settings
- Verify server is running
- Check browser console for errors

**Messages Not Appearing**
- Verify room ID is correct
- Check WebSocket connection status
- Review server logs

## License

MIT License - use freely for any project.

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

## Author

Built with ❤️ using Scala and Akka

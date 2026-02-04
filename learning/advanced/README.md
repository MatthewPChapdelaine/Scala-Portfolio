# Advanced Scala Programs

This directory contains 8 production-quality advanced Scala programs demonstrating modern Scala idioms, functional programming, OOP patterns, and concurrent programming techniques.

## Programs Overview

### 1. MultiThreadedServer.scala
**Concurrent TCP server using Futures and thread pools**

- Non-blocking connection handling
- Thread pool with configurable size
- Connection statistics and monitoring
- Request/response protocol
- Command processing (PING, TIME, ECHO, STATS)
- Graceful shutdown

**Compile & Run:**
```bash
scalac MultiThreadedServer.scala
scala MultiThreadedServer [port]

# Test with:
telnet localhost 8080
# or
echo "PING" | nc localhost 8080
```

### 2. DesignPatterns.scala
**Implementation of 7 design patterns using Scala idioms**

Patterns included:
1. **Singleton** - Using Scala objects
2. **Factory** - Companion objects and apply methods
3. **Observer** - Functional callbacks and traits
4. **Strategy** - Function parameters and traits
5. **Decorator** - Implicit classes and wrapper pattern
6. **Builder** - Case class copy and fluent API
7. **Adapter** - Implicit conversions

**Compile & Run:**
```bash
scalac DesignPatterns.scala
scala DesignPatterns
```

### 3. WebFramework.scala
**Mini HTTP framework with routing and middleware**

Features:
- HTTP request/response handling
- Route registration (GET, POST, PUT, DELETE)
- Path parameters (`/users/:id`)
- Query string parsing
- Middleware pipeline (logging, CORS, error handling)
- JSON response support

**Compile & Run:**
```bash
scalac WebFramework.scala
scala WebFramework

# Test with:
curl http://localhost:8080/
curl http://localhost:8080/users
curl http://localhost:8080/users/1
curl -X POST http://localhost:8080/users -d '{"name":"John","email":"john@example.com"}'
```

### 4. DatabaseORM.scala
**Simple ORM with connection pooling and query builder**

Features:
- Connection pooling with resource management
- CRUD operations (Create, Read, Update, Delete)
- Query builder with method chaining
- Transaction support
- Repository pattern
- Type-safe queries

**Compile & Run:**
```bash
# Requires H2 database driver
# Download: http://www.h2database.com/html/download.html

scalac -classpath ".:h2.jar" DatabaseORM.scala
scala -classpath ".:h2.jar" DatabaseORM
```

### 5. GraphAlgorithms.scala
**Comprehensive graph algorithms with immutable collections**

Algorithms:
- **BFS** (Breadth-First Search)
- **DFS** (Depth-First Search)
- **Dijkstra's** Shortest Path
- **Topological Sort** (DFS and Kahn's algorithm)
- **Cycle Detection** (directed and undirected)
- **Connected Components**
- **Strongly Connected Components** (Kosaraju's)
- **Minimum Spanning Tree** (Kruskal's with Union-Find)

**Compile & Run:**
```bash
scalac GraphAlgorithms.scala
scala GraphAlgorithms
```

### 6. CompressionTool.scala
**Huffman coding compression/decompression**

Features:
- Huffman tree construction
- Optimal prefix code generation
- Text compression and decompression
- Compression ratio calculation
- File I/O support
- Interactive demo and benchmarks

**Compile & Run:**
```bash
scalac CompressionTool.scala
scala CompressionTool demo
scala CompressionTool compress "Hello World"
scala CompressionTool compress-file input.txt
scala CompressionTool decompress-file input.txt.huff
scala CompressionTool benchmark
```

### 7. MemoryPool.scala
**Object pool pattern with concurrency primitives**

Features:
- Generic object pool implementation
- Thread-safe borrowing/returning
- Configurable pool size and timeout
- Pool expansion strategy
- Statistics and monitoring
- Performance benchmarks (pooled vs non-pooled)
- Concurrent access testing

**Compile & Run:**
```bash
scalac MemoryPool.scala
scala MemoryPool
```

### 8. LexerParser.scala
**Expression lexer and parser with AST evaluation**

Features:
- Lexical analysis with position tracking
- Recursive descent parser
- Abstract Syntax Tree (AST) construction
- Expression evaluation
- Support for +, -, *, /, parentheses
- Unary operators
- Pretty printing
- Interactive REPL
- Comprehensive test suite

**Compile & Run:**
```bash
scalac LexerParser.scala
scala LexerParser                    # Run demo, tests, and REPL
scala LexerParser "2 + 3 * 4"       # Evaluate expression
```

**REPL Commands:**
```
> 2 + 3 * 4
  = 14.0
> :tokens 2 + 3
> :ast (5 + 3) * 2
> :help
> :quit
```

## Common Features Across All Programs

### Scala Idioms Used
- **Case classes** for immutable data structures
- **Pattern matching** for control flow
- **Traits** for polymorphism and mixins
- **Companion objects** for factory methods
- **Implicits** for conversions and enrichment
- **For-comprehensions** for monadic operations
- **Higher-order functions** and functional composition
- **Sealed traits** for ADTs

### Error Handling
- `Try[T]` for recoverable errors
- `Either[L, R]` for typed errors
- Custom exception types
- Graceful degradation

### Concurrency
- `Future` for asynchronous operations
- `ExecutionContext` for thread pools
- `Atomic` types for lock-free operations
- Thread-safe collections

### Documentation
- Scaladoc comments
- Inline explanations
- Usage examples
- Clear compile/run instructions

## Building with scala-cli

All programs can be compiled and run using `scala-cli`:

```bash
# Compile
scala-cli compile MultiThreadedServer.scala

# Run
scala-cli MultiThreadedServer.scala

# With dependencies (if needed)
scala-cli --dep com.h2database:h2:2.1.214 DatabaseORM.scala
```

## Building with scalac

Traditional compilation:

```bash
# Compile
scalac Program.scala

# Run
scala Program [args]

# With classpath
scalac -classpath ".:lib/*" Program.scala
scala -classpath ".:lib/*" Program [args]
```

## Dependencies

Most programs use only the Scala standard library. Exceptions:

- **DatabaseORM.scala**: Requires H2 database JDBC driver
  - Download: http://www.h2database.com/
  - Or use: `scala-cli --dep com.h2database:h2:2.1.214`

## Testing

Each program includes:
- Working main methods with demonstrations
- Example use cases
- Self-contained tests
- Error handling verification

Run any program without arguments to see its demo/test output.

## Learning Objectives

These programs demonstrate:

1. **Concurrency** - Thread pools, futures, atomics, synchronization
2. **Design Patterns** - Gang of Four patterns adapted to Scala
3. **Networking** - TCP servers, HTTP protocol implementation
4. **Data Structures** - Graphs, trees, pools, queues
5. **Algorithms** - Graph traversal, compression, parsing
6. **Functional Programming** - Immutability, higher-order functions, recursion
7. **Object-Oriented** - Traits, inheritance, polymorphism
8. **Type Safety** - Generic types, type parameters, phantom types
9. **Resource Management** - Connection pooling, lifecycle management
10. **Testing** - Unit tests, benchmarks, integration tests

## Architecture Patterns

- **Repository Pattern** (DatabaseORM)
- **Factory Pattern** (DesignPatterns, GraphAlgorithms)
- **Strategy Pattern** (DesignPatterns, GraphAlgorithms)
- **Observer Pattern** (DesignPatterns, MultiThreadedServer)
- **Builder Pattern** (DesignPatterns, GraphAlgorithms)
- **Object Pool Pattern** (MemoryPool, DatabaseORM)
- **Middleware Pattern** (WebFramework)
- **Recursive Descent** (LexerParser)

## Performance Considerations

- Connection pooling for database access
- Object pooling to reduce allocation overhead
- Immutable collections with structural sharing
- Tail recursion for stack safety
- Lazy evaluation where appropriate
- Thread-safe concurrent collections

## Further Enhancements

Possible improvements:
- Add logging framework (SLF4J + Logback)
- Add JSON library (Circe, Play JSON)
- Add testing framework (ScalaTest, Specs2)
- Add build tool configuration (sbt, Mill)
- Add CI/CD configuration
- Add more comprehensive error types
- Add metric collection and monitoring
- Add distributed tracing

## Resources

- [Scala Documentation](https://docs.scala-lang.org/)
- [Scala Book](https://docs.scala-lang.org/scala3/book/introduction.html)
- [Functional Programming in Scala](https://www.manning.com/books/functional-programming-in-scala)
- [Programming in Scala](https://www.artima.com/shop/programming_in_scala_5ed)

## License

These programs are educational examples. Feel free to use and modify them for learning purposes.

---

**Created with ❤️ using Scala 2.13/3.x compatible code**

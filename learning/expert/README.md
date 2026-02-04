# Expert-Level Programming Projects

This directory contains 6 production-quality expert-level programs demonstrating advanced concepts in software engineering.

## Programs Overview

### 1. **compiler-interpreter** - Complete Language Interpreter
A full-featured interpreter for a custom programming language with:
- **Lexer**: Tokenizes source code with proper error handling
- **Parser**: Builds Abstract Syntax Tree (AST) from tokens
- **Evaluator**: Executes AST with environment-based symbol tables
- **Features**:
  - Variables with dynamic typing
  - Functions with closures
  - Control flow (if/else, while loops)
  - Operators (arithmetic, comparison, logical)
  - REPL interface for interactive programming

**Run:**
```bash
# For C#: csc compiler-interpreter.cs && ./compiler-interpreter.exe
# For PHP: php compiler-interpreter.php
# For Ruby: ruby compiler-interpreter.rb
# For C: gcc -o compiler-interpreter compiler-interpreter.c && ./compiler-interpreter
# For Kotlin: kotlinc compiler-interpreter.kt -include-runtime -d compiler-interpreter.jar && java -jar compiler-interpreter.jar
# For Scala: scalac compiler-interpreter.scala && scala CompilerInterpreter
```

### 2. **distributed-system** - Raft Consensus System
Multi-node distributed system implementing the Raft consensus algorithm:
- **Leader Election**: Automatic leader selection with timeout-based voting
- **Log Replication**: Consistent log distribution across cluster
- **Failure Detection**: Heartbeat monitoring and automatic recovery
- **Features**:
  - 5-node cluster simulation
  - Leader failover demonstration
  - Commit index tracking
  - Network partition handling

**Run:**
```bash
# Start a 5-node cluster and demonstrate consensus
# Program automatically simulates leader election and log replication
```

### 3. **machine-learning** - ML Algorithms from Scratch
Complete machine learning library with no external ML dependencies:
- **Linear Regression**: Gradient descent optimization
- **Logistic Regression**: Binary classification
- **Neural Network**: Multi-layer with backpropagation
- **Features**:
  - Matrix operations library
  - Activation functions (Sigmoid, ReLU, Tanh)
  - Training with gradient descent
  - Dataset generation utilities
  - Performance metrics (MSE, R², Accuracy)

**Run:**
```bash
# Trains models on synthetic datasets and shows predictions
```

### 4. **async-task-queue** - Production Job Queue
High-performance asynchronous task queue system:
- **Priority Queue**: Multi-level priority task scheduling
- **Worker Pool**: Concurrent task execution
- **Retry Logic**: Exponential backoff for failed tasks
- **Dead-Letter Queue**: Handles permanently failed tasks
- **Persistence**: Task state saved to disk
- **Metrics**: Throughput, latency, success/failure tracking

**Run:**
```bash
# Starts worker pool and processes various task types
# Demonstrates backpressure handling and retry mechanisms
```

### 5. **protocol-implementation** - WebSocket Protocol
Complete WebSocket protocol implementation (RFC 6455):
- **Frame Parsing**: Binary protocol encoding/decoding
- **Connection Management**: Handshake, heartbeat, graceful closure
- **Server & Client**: Both sides of the protocol
- **Demo Application**: Real-time chat system
- **Features**:
  - Text and binary frame support
  - Ping/Pong heartbeats
  - Proper masking (client->server)
  - Multiple concurrent connections

**Run:**
```bash
# Starts WebSocket server and simulates multiple chat clients
```

### 6. **real-time-system** - Stream Processing Pipeline
Real-time data stream processing engine:
- **Window Operations**: Tumbling, sliding, and session windows
- **Aggregations**: Count, sum, average, custom aggregators
- **Transformations**: Map, filter, flatMap operations
- **Backpressure**: Multiple strategies (drop, block, buffer)
- **Metrics**: Throughput, latency (avg, P95), error tracking

**Run:**
```bash
# Processes sensor data stream with windowed aggregations
# Demonstrates real-time filtering and alerting
```

## Implementation Quality

All programs feature:
- ✅ **Production-ready code** with error handling
- ✅ **Comprehensive documentation** inline
- ✅ **Working demos** that showcase functionality
- ✅ **Clean architecture** with separation of concerns
- ✅ **Performance optimizations** where applicable
- ✅ **Proper resource management** (cleanup, disposal)

## Compilation & Execution

### C#
```bash
csc <program>.cs
./<program>.exe
```

### PHP
```bash
php <program>.php
# For demo: php <program>.php demo
```

### Ruby
```bash
ruby <program>.rb
# For demo: ruby <program>.rb demo
```

### C
```bash
gcc -o <program> <program>.c -lpthread -lm
./<program>
```

### Kotlin
```bash
kotlinc <program>.kt -include-runtime -d <program>.jar
java -jar <program>.jar
```

### Scala
```bash
scalac <program>.scala
scala <MainClass>
```

## Learning Outcomes

These programs demonstrate:
- **Systems Programming**: Network protocols, concurrency, distributed systems
- **Algorithm Design**: Consensus algorithms, ML optimization, stream processing
- **Software Architecture**: Clean separation, extensibility, maintainability
- **Performance Engineering**: Efficient data structures, async I/O, backpressure
- **Production Practices**: Error handling, logging, metrics, testing

## Next Steps

- Explore the source code to understand implementation details
- Modify programs to experiment with different configurations
- Extend functionality with additional features
- Use as reference for building similar systems

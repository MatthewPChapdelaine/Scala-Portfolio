# Scala Project Template

A basic Scala project structure with SBT build system.

## Structure

```
scala-project-template/
├── src/
│   ├── main/
│   │   └── scala/
│   │       └── Main.scala       # Main application code
│   └── test/
│       └── scala/
│           └── MainTest.scala   # Unit tests (ScalaTest)
├── project/
│   └── build.properties         # SBT version
├── build.sbt                    # SBT build configuration
└── README.md                   # This file
```

## Setup

```bash
# Install Scala and SBT
# https://www.scala-lang.org/download/

# Or use SDKMAN:
# sdk install scala
# sdk install sbt

# Download dependencies
sbt update
```

## Usage

```bash
# Run the application
sbt run

# Or compile and run
sbt compile
sbt "runMain Main"
```

## Testing

```bash
# Run all tests
sbt test

# Run specific test class
sbt "testOnly MainTest"

# Run tests with coverage
sbt coverage test coverageReport
```

## Build

```bash
# Compile project
sbt compile

# Create JAR
sbt package

# Create fat JAR (with dependencies)
sbt assembly
```

## Development

1. Install Scala and SBT
2. Run `sbt compile` to compile the project
3. Make your changes in `src/main/scala/`
4. Write tests in `src/test/scala/`
5. Run `sbt test` before committing

## REPL

```bash
# Start Scala REPL with project loaded
sbt console
```

## Continuous Development

```bash
# Auto-compile on file changes
sbt ~compile

# Auto-test on file changes
sbt ~test

# Auto-run on file changes
sbt ~run
```

## Code Formatting

```bash
# Format code with Scalafmt (if configured)
sbt scalafmt
```

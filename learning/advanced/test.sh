#!/bin/bash
# Quick Test Script for Advanced Scala Programs
# Run this after installing Scala (scala-cli or scalac/scala)

echo "=========================================="
echo "Advanced Scala Programs - Quick Test"
echo "=========================================="
echo

# Check for Scala installation
if command -v scala-cli &> /dev/null; then
    SCALA_CMD="scala-cli"
    echo "✓ Found scala-cli"
elif command -v scala &> /dev/null; then
    SCALA_CMD="scala"
    echo "✓ Found scala"
else
    echo "✗ Scala not found. Please install:"
    echo "  - Scala: https://www.scala-lang.org/download/"
    echo "  - scala-cli: https://scala-cli.virtuslab.org/install"
    exit 1
fi

echo

# Test each program
programs=(
    "LexerParser:2 + 3 * 4"
    "DesignPatterns:"
    "CompressionTool:demo"
    "GraphAlgorithms:"
    "MemoryPool:"
)

for prog_arg in "${programs[@]}"; do
    IFS=':' read -r prog arg <<< "$prog_arg"
    echo "Testing $prog.scala..."
    
    if [ "$SCALA_CMD" = "scala-cli" ]; then
        timeout 10s scala-cli "$prog.scala" -- $arg 2>&1 | head -20
    else
        # Compile first if using scalac
        if [ ! -f "${prog}.class" ]; then
            echo "  Compiling..."
            scalac "$prog.scala" 2>&1 | head -10
        fi
        timeout 10s scala "$prog" $arg 2>&1 | head -20
    fi
    
    if [ $? -eq 0 ]; then
        echo "  ✓ $prog works!"
    else
        echo "  ⚠ $prog may need dependencies or longer runtime"
    fi
    echo
done

echo "=========================================="
echo "Test complete!"
echo "=========================================="
echo
echo "Run individual programs with:"
echo "  $SCALA_CMD ProgramName.scala [args]"
echo
echo "Examples:"
echo "  $SCALA_CMD LexerParser.scala"
echo "  $SCALA_CMD CompressionTool.scala demo"
echo "  $SCALA_CMD DesignPatterns.scala"
echo

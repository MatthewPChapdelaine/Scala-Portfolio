/**
 * LexerParser.scala
 * 
 * Complete lexer and parser implementation for mathematical expressions.
 * Demonstrates tokenization, recursive descent parsing, AST construction,
 * and expression evaluation using functional programming techniques.
 * 
 * Grammar:
 *   Expression := Term (('+' | '-') Term)*
 *   Term       := Factor (('*' | '/') Factor)*
 *   Factor     := Number | '(' Expression ')' | UnaryOp Factor
 *   UnaryOp    := '+' | '-'
 *   Number     := [0-9]+ ('.' [0-9]+)?
 * 
 * Features:
 * - Lexical analysis with position tracking
 * - Recursive descent parser
 * - Abstract Syntax Tree (AST) representation
 * - Expression evaluation with error handling
 * - Support for operators: +, -, *, /, (, )
 * - Pretty printing of AST
 * - REPL for interactive testing
 * 
 * Compile: scalac LexerParser.scala
 * Or use: scala-cli LexerParser.scala
 * Run: scala LexerParser
 */

import scala.util.{Try, Success, Failure}
import scala.util.matching.Regex
import scala.annotation.tailrec

// ============================================================================
// TOKENS
// ============================================================================

/** Token position in source code */
case class Position(line: Int, column: Int) {
  override def toString: String = s"$line:$column"
}

/** Token types */
sealed trait Token {
  def position: Position
  def lexeme: String
}

case class NumberToken(value: Double, position: Position, lexeme: String) extends Token
case class OperatorToken(op: String, position: Position, lexeme: String) extends Token
case class ParenToken(paren: String, position: Position, lexeme: String) extends Token
case class EOFToken(position: Position) extends Token {
  override def lexeme: String = "<EOF>"
}

// ============================================================================
// LEXER
// ============================================================================

/**
 * Lexical analyzer - converts source code to tokens.
 */
class Lexer(input: String) {
  
  private var position = 0
  private var line = 1
  private var column = 1
  
  private def current: Char = if (position < input.length) input(position) else '\u0000'
  private def peek(offset: Int = 1): Char = {
    val pos = position + offset
    if (pos < input.length) input(pos) else '\u0000'
  }
  
  private def advance(): Unit = {
    if (position < input.length) {
      if (current == '\n') {
        line += 1
        column = 1
      } else {
        column += 1
      }
      position += 1
    }
  }
  
  private def skipWhitespace(): Unit = {
    while (current.isWhitespace) advance()
  }
  
  private def getCurrentPosition: Position = Position(line, column)
  
  /**
   * Read a number token (integer or floating-point).
   */
  private def readNumber(): NumberToken = {
    val start = getCurrentPosition
    val startPos = position
    
    while (current.isDigit) advance()
    
    // Check for decimal point
    if (current == '.' && peek().isDigit) {
      advance() // Skip '.'
      while (current.isDigit) advance()
    }
    
    val lexeme = input.substring(startPos, position)
    val value = lexeme.toDouble
    
    NumberToken(value, start, lexeme)
  }
  
  /**
   * Read an operator token.
   */
  private def readOperator(): OperatorToken = {
    val pos = getCurrentPosition
    val op = current.toString
    advance()
    OperatorToken(op, pos, op)
  }
  
  /**
   * Read next token from input.
   */
  def nextToken(): Token = {
    skipWhitespace()
    
    if (position >= input.length) {
      return EOFToken(getCurrentPosition)
    }
    
    current match {
      case c if c.isDigit => readNumber()
      case '+' | '-' | '*' | '/' => readOperator()
      case '(' | ')' =>
        val pos = getCurrentPosition
        val paren = current.toString
        advance()
        ParenToken(paren, pos, paren)
      case c =>
        throw new LexerException(s"Unexpected character: '$c'", getCurrentPosition)
    }
  }
  
  /**
   * Tokenize entire input.
   */
  def tokenize(): List[Token] = {
    val tokens = scala.collection.mutable.ListBuffer[Token]()
    var token = nextToken()
    
    while (!token.isInstanceOf[EOFToken]) {
      tokens += token
      token = nextToken()
    }
    
    tokens += token // Add EOF
    tokens.toList
  }
}

/** Lexer exception */
class LexerException(message: String, position: Position) 
  extends Exception(s"Lexer error at $position: $message")

// ============================================================================
// ABSTRACT SYNTAX TREE (AST)
// ============================================================================

/** Base trait for AST nodes */
sealed trait Expr {
  def eval(): Double
  def pretty: String
}

/** Number literal */
case class NumberExpr(value: Double) extends Expr {
  override def eval(): Double = value
  override def pretty: String = value.toString
}

/** Binary operation */
case class BinaryExpr(left: Expr, op: String, right: Expr) extends Expr {
  override def eval(): Double = op match {
    case "+" => left.eval() + right.eval()
    case "-" => left.eval() - right.eval()
    case "*" => left.eval() * right.eval()
    case "/" =>
      val rightVal = right.eval()
      if (rightVal == 0) throw new EvalException("Division by zero")
      left.eval() / rightVal
    case _ => throw new EvalException(s"Unknown operator: $op")
  }
  
  override def pretty: String = s"(${left.pretty} $op ${right.pretty})"
}

/** Unary operation */
case class UnaryExpr(op: String, expr: Expr) extends Expr {
  override def eval(): Double = op match {
    case "+" => expr.eval()
    case "-" => -expr.eval()
    case _ => throw new EvalException(s"Unknown unary operator: $op")
  }
  
  override def pretty: String = s"($op${expr.pretty})"
}

/** Evaluation exception */
class EvalException(message: String) extends Exception(s"Evaluation error: $message")

// ============================================================================
// PARSER
// ============================================================================

/**
 * Recursive descent parser for mathematical expressions.
 */
class Parser(tokens: List[Token]) {
  
  private var position = 0
  
  private def current: Token = 
    if (position < tokens.length) tokens(position) else tokens.last
  
  private def peek(offset: Int = 1): Token = {
    val pos = position + offset
    if (pos < tokens.length) tokens(pos) else tokens.last
  }
  
  private def advance(): Unit = {
    if (position < tokens.length - 1) position += 1
  }
  
  private def expect(condition: Token => Boolean, message: String): Token = {
    val token = current
    if (!condition(token)) {
      throw new ParserException(s"$message at ${token.position}, got: ${token.lexeme}")
    }
    advance()
    token
  }
  
  /**
   * Parse entry point.
   * Expression := Term (('+' | '-') Term)*
   */
  def parseExpression(): Expr = {
    var left = parseTerm()
    
    while (current.isInstanceOf[OperatorToken]) {
      val opToken = current.asInstanceOf[OperatorToken]
      if (opToken.op == "+" || opToken.op == "-") {
        advance()
        val right = parseTerm()
        left = BinaryExpr(left, opToken.op, right)
      } else {
        return left
      }
    }
    
    left
  }
  
  /**
   * Parse term.
   * Term := Factor (('*' | '/') Factor)*
   */
  private def parseTerm(): Expr = {
    var left = parseFactor()
    
    while (current.isInstanceOf[OperatorToken]) {
      val opToken = current.asInstanceOf[OperatorToken]
      if (opToken.op == "*" || opToken.op == "/") {
        advance()
        val right = parseFactor()
        left = BinaryExpr(left, opToken.op, right)
      } else {
        return left
      }
    }
    
    left
  }
  
  /**
   * Parse factor.
   * Factor := Number | '(' Expression ')' | UnaryOp Factor
   */
  private def parseFactor(): Expr = {
    current match {
      // Number
      case NumberToken(value, _, _) =>
        advance()
        NumberExpr(value)
      
      // Parenthesized expression
      case ParenToken("(", _, _) =>
        advance()
        val expr = parseExpression()
        expect(
          _.isInstanceOf[ParenToken] && _.asInstanceOf[ParenToken].paren == ")",
          "Expected ')'"
        )
        expr
      
      // Unary operator
      case OperatorToken(op @ ("+" | "-"), _, _) =>
        advance()
        val expr = parseFactor()
        UnaryExpr(op, expr)
      
      case token =>
        throw new ParserException(s"Unexpected token at ${token.position}: ${token.lexeme}")
    }
  }
  
  /**
   * Parse complete expression and ensure no tokens remain.
   */
  def parse(): Expr = {
    val expr = parseExpression()
    
    if (!current.isInstanceOf[EOFToken]) {
      throw new ParserException(s"Unexpected token after expression: ${current.lexeme}")
    }
    
    expr
  }
}

/** Parser exception */
class ParserException(message: String) extends Exception(s"Parser error: $message")

// ============================================================================
// EXPRESSION EVALUATOR
// ============================================================================

/**
 * High-level interface for parsing and evaluating expressions.
 */
object ExpressionEvaluator {
  
  def eval(input: String): Try[Double] = Try {
    val lexer = new Lexer(input)
    val tokens = lexer.tokenize()
    val parser = new Parser(tokens)
    val ast = parser.parse()
    ast.eval()
  }
  
  def parse(input: String): Try[Expr] = Try {
    val lexer = new Lexer(input)
    val tokens = lexer.tokenize()
    val parser = new Parser(tokens)
    parser.parse()
  }
  
  def tokenize(input: String): Try[List[Token]] = Try {
    val lexer = new Lexer(input)
    lexer.tokenize()
  }
}

// ============================================================================
// PRETTY PRINTER
// ============================================================================

object PrettyPrinter {
  
  /**
   * Print AST with indentation.
   */
  def printAST(expr: Expr, indent: Int = 0): Unit = {
    val prefix = "  " * indent
    
    expr match {
      case NumberExpr(value) =>
        println(s"${prefix}Number($value)")
        
      case UnaryExpr(op, operand) =>
        println(s"${prefix}UnaryOp($op)")
        printAST(operand, indent + 1)
        
      case BinaryExpr(left, op, right) =>
        println(s"${prefix}BinaryOp($op)")
        printAST(left, indent + 1)
        printAST(right, indent + 1)
    }
  }
  
  /**
   * Convert token list to string.
   */
  def tokensToString(tokens: List[Token]): String = {
    tokens.map {
      case NumberToken(value, pos, _) => s"NUMBER($value)@$pos"
      case OperatorToken(op, pos, _) => s"OP($op)@$pos"
      case ParenToken(paren, pos, _) => s"PAREN($paren)@$pos"
      case EOFToken(pos) => s"EOF@$pos"
    }.mkString(", ")
  }
}

// ============================================================================
// REPL (Read-Eval-Print Loop)
// ============================================================================

object REPL {
  
  def run(): Unit = {
    println("=" * 70)
    println("Expression Evaluator REPL")
    println("=" * 70)
    println("Enter mathematical expressions to evaluate.")
    println("Commands: :tokens, :ast, :help, :quit")
    println()
    
    var continue = true
    val reader = scala.io.StdIn
    
    while (continue) {
      print("> ")
      val input = reader.readLine()
      
      if (input == null || input.trim.isEmpty) {
        // Skip empty lines
      } else if (input.startsWith(":")) {
        input.trim match {
          case ":quit" | ":exit" | ":q" =>
            continue = false
            println("Goodbye!")
            
          case ":help" | ":h" =>
            println("""
              |Available commands:
              |  :tokens  - Show tokenization of last expression
              |  :ast     - Show AST of last expression
              |  :help    - Show this help message
              |  :quit    - Exit REPL
              |
              |Supported operators: + - * / ( )
              |Examples:
              |  2 + 3 * 4
              |  (5 + 3) * 2
              |  -5 + 10
              |  100 / (2 + 3)
            """.stripMargin)
            
          case cmd if cmd.startsWith(":tokens") =>
            val expr = if (cmd.length > 7) cmd.substring(8) else {
              print("Expression: ")
              reader.readLine()
            }
            ExpressionEvaluator.tokenize(expr) match {
              case Success(tokens) =>
                println(PrettyPrinter.tokensToString(tokens))
              case Failure(ex) =>
                println(s"Error: ${ex.getMessage}")
            }
            
          case cmd if cmd.startsWith(":ast") =>
            val expr = if (cmd.length > 4) cmd.substring(5) else {
              print("Expression: ")
              reader.readLine()
            }
            ExpressionEvaluator.parse(expr) match {
              case Success(ast) =>
                println("\nAST:")
                PrettyPrinter.printAST(ast)
                println(s"\nPretty: ${ast.pretty}")
              case Failure(ex) =>
                println(s"Error: ${ex.getMessage}")
            }
            
          case unknown =>
            println(s"Unknown command: $unknown")
            println("Type :help for available commands")
        }
      } else {
        // Evaluate expression
        ExpressionEvaluator.eval(input) match {
          case Success(result) =>
            println(s"  = $result")
          case Failure(ex) =>
            println(s"  Error: ${ex.getMessage}")
        }
      }
    }
  }
}

// ============================================================================
// TEST SUITE
// ============================================================================

object Tests {
  
  def runTests(): Unit = {
    println("=" * 70)
    println("RUNNING TESTS")
    println("=" * 70)
    
    var passed = 0
    var failed = 0
    
    def test(name: String, expr: String, expected: Double): Unit = {
      print(f"  $name%-40s ... ")
      ExpressionEvaluator.eval(expr) match {
        case Success(result) if math.abs(result - expected) < 0.0001 =>
          println("✓")
          passed += 1
        case Success(result) =>
          println(s"✗ (expected $expected, got $result)")
          failed += 1
        case Failure(ex) =>
          println(s"✗ (${ex.getMessage})")
          failed += 1
      }
    }
    
    def testError(name: String, expr: String): Unit = {
      print(f"  $name%-40s ... ")
      ExpressionEvaluator.eval(expr) match {
        case Failure(_) =>
          println("✓")
          passed += 1
        case Success(result) =>
          println(s"✗ (expected error, got $result)")
          failed += 1
      }
    }
    
    // Basic arithmetic
    test("Simple addition", "2 + 3", 5.0)
    test("Simple subtraction", "10 - 4", 6.0)
    test("Simple multiplication", "3 * 4", 12.0)
    test("Simple division", "15 / 3", 5.0)
    
    // Operator precedence
    test("Addition and multiplication", "2 + 3 * 4", 14.0)
    test("Mixed operators", "10 - 2 * 3", 4.0)
    test("Division and addition", "20 / 4 + 5", 10.0)
    
    // Parentheses
    test("Parenthesized addition", "(2 + 3) * 4", 20.0)
    test("Nested parentheses", "((2 + 3) * 4) / 5", 4.0)
    test("Multiple parentheses", "(5 + 3) * (2 + 1)", 24.0)
    
    // Unary operators
    test("Unary minus", "-5 + 10", 5.0)
    test("Unary plus", "+5 + 3", 8.0)
    test("Double unary", "--5", 5.0)
    test("Unary with multiplication", "-3 * 4", -12.0)
    
    // Floating-point
    test("Decimal addition", "1.5 + 2.5", 4.0)
    test("Decimal multiplication", "2.5 * 4", 10.0)
    test("Decimal division", "7.5 / 2.5", 3.0)
    
    // Complex expressions
    test("Complex 1", "2 + 3 * 4 - 5", 9.0)
    test("Complex 2", "(10 + 5) / 3", 5.0)
    test("Complex 3", "100 / (2 + 3) * 2", 40.0)
    test("Complex 4", "-(5 + 3) * 2", -16.0)
    
    // Error cases
    testError("Division by zero", "5 / 0")
    testError("Invalid syntax 1", "2 +")
    testError("Invalid syntax 2", "+ 2")
    testError("Unclosed parenthesis", "(2 + 3")
    testError("Unmatched closing paren", "2 + 3)")
    
    println("-" * 70)
    println(f"Results: $passed passed, $failed failed")
    println("=" * 70)
  }
}

// ============================================================================
// DEMO
// ============================================================================

object Demo {
  
  def run(): Unit = {
    println("\n" + "=" * 70)
    println("EXPRESSION EVALUATOR DEMO")
    println("=" * 70)
    
    val examples = List(
      "2 + 3",
      "10 - 4 * 2",
      "(5 + 3) * 2",
      "100 / (2 + 3)",
      "-5 + 10",
      "2.5 * 4",
      "((2 + 3) * 4) / 5",
      "1 + 2 + 3 + 4 + 5"
    )
    
    examples.foreach { expr =>
      println(s"\nExpression: $expr")
      println("-" * 70)
      
      // Tokenization
      ExpressionEvaluator.tokenize(expr) match {
        case Success(tokens) =>
          println(s"Tokens: ${PrettyPrinter.tokensToString(tokens.init)}") // Skip EOF
        case Failure(ex) =>
          println(s"Tokenization error: ${ex.getMessage}")
      }
      
      // Parsing and AST
      ExpressionEvaluator.parse(expr) match {
        case Success(ast) =>
          println(s"AST: ${ast.pretty}")
          
          // Evaluation
          Try(ast.eval()) match {
            case Success(result) =>
              println(s"Result: $result")
            case Failure(ex) =>
              println(s"Evaluation error: ${ex.getMessage}")
          }
          
        case Failure(ex) =>
          println(s"Parsing error: ${ex.getMessage}")
      }
    }
    
    println("\n" + "=" * 70)
  }
}

// ============================================================================
// MAIN APPLICATION
// ============================================================================

object LexerParser extends App {
  
  if (args.isEmpty) {
    // Run demo and tests, then start REPL
    Demo.run()
    Tests.runTests()
    println()
    REPL.run()
  } else {
    // Evaluate command-line expression
    val expr = args.mkString(" ")
    ExpressionEvaluator.eval(expr) match {
      case Success(result) =>
        println(result)
        System.exit(0)
      case Failure(ex) =>
        println(s"Error: ${ex.getMessage}")
        System.exit(1)
    }
  }
}

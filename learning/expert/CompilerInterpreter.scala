/**
 * CompilerInterpreter.scala
 * A complete interpreter with lexer, parser, AST, and REPL for a simple functional language.
 * 
 * Language features:
 * - Variables: let x = 10
 * - Functions: fn(x, y) => x + y
 * - Arithmetic: +, -, *, /
 * - Conditionals: if (condition) then value else value
 * - Lists: [1, 2, 3]
 * 
 * Compile: scalac CompilerInterpreter.scala
 * Run: scala CompilerInterpreter
 */

import scala.util.{Try, Success, Failure}
import scala.io.StdIn

// AST Definitions
sealed trait Expr
case class NumLit(value: Double) extends Expr
case class BoolLit(value: Boolean) extends Expr
case class StringLit(value: String) extends Expr
case class Variable(name: String) extends Expr
case class BinOp(op: String, left: Expr, right: Expr) extends Expr
case class If(condition: Expr, thenBranch: Expr, elseBranch: Expr) extends Expr
case class Let(name: String, value: Expr) extends Expr
case class Function(params: List[String], body: Expr) extends Expr
case class Call(func: Expr, args: List[Expr]) extends Expr
case class ListExpr(elements: List[Expr]) extends Expr

// Token Definitions
sealed trait Token
case class TNumber(value: Double) extends Token
case class TString(value: String) extends Token
case class TIdentifier(name: String) extends Token
case class TOperator(op: String) extends Token
case class TKeyword(keyword: String) extends Token
case object TLParen extends Token
case object TRParen extends Token
case object TLBracket extends Token
case object TRBracket extends Token
case object TComma extends Token
case object TEquals extends Token
case object TArrow extends Token
case object TEOF extends Token

// Lexer
class Lexer(input: String) {
  private var pos = 0
  
  private def current: Char = if (pos < input.length) input(pos) else '\u0000'
  private def advance(): Unit = pos += 1
  private def skipWhitespace(): Unit = while (current.isWhitespace) advance()
  
  def tokenize(): List[Token] = {
    val tokens = scala.collection.mutable.ListBuffer[Token]()
    
    while (pos < input.length) {
      skipWhitespace()
      if (pos >= input.length) return tokens.toList
      
      current match {
        case '(' => tokens += TLParen; advance()
        case ')' => tokens += TRParen; advance()
        case '[' => tokens += TLBracket; advance()
        case ']' => tokens += TRBracket; advance()
        case ',' => tokens += TComma; advance()
        case '=' =>
          advance()
          if (current == '=' || current == '>') {
            if (current == '>') {
              tokens += TArrow
              advance()
            } else {
              tokens += TOperator("==")
              advance()
            }
          } else {
            tokens += TEquals
          }
        case '+' | '-' | '*' | '/' | '<' | '>' | '!' =>
          val op = current.toString
          advance()
          if (current == '=') {
            tokens += TOperator(op + "=")
            advance()
          } else {
            tokens += TOperator(op)
          }
        case '"' =>
          advance()
          val sb = new StringBuilder
          while (current != '"' && current != '\u0000') {
            sb += current
            advance()
          }
          if (current == '"') advance()
          tokens += TString(sb.toString)
        case c if c.isDigit =>
          val sb = new StringBuilder
          while (current.isDigit || current == '.') {
            sb += current
            advance()
          }
          tokens += TNumber(sb.toString.toDouble)
        case c if c.isLetter || c == '_' =>
          val sb = new StringBuilder
          while (current.isLetterOrDigit || current == '_') {
            sb += current
            advance()
          }
          val word = sb.toString
          word match {
            case "let" | "if" | "then" | "else" | "fn" | "true" | "false" =>
              tokens += TKeyword(word)
            case _ =>
              tokens += TIdentifier(word)
          }
        case _ => advance()
      }
    }
    
    tokens.toList :+ TEOF
  }
}

// Parser
class Parser(tokens: List[Token]) {
  private var pos = 0
  
  private def current: Token = if (pos < tokens.length) tokens(pos) else TEOF
  private def advance(): Token = { val t = current; pos += 1; t }
  private def peek(offset: Int = 1): Token = 
    if (pos + offset < tokens.length) tokens(pos + offset) else TEOF
  
  def parse(): Try[Expr] = Try {
    val result = parseExpression()
    if (current != TEOF) throw new Exception(s"Unexpected token: $current")
    result
  }
  
  private def parseExpression(): Expr = current match {
    case TKeyword("let") => parseLet()
    case TKeyword("if") => parseIf()
    case TKeyword("fn") => parseFunction()
    case _ => parseComparison()
  }
  
  private def parseLet(): Expr = {
    advance() // consume 'let'
    val name = current match {
      case TIdentifier(n) => advance(); n
      case _ => throw new Exception("Expected identifier after 'let'")
    }
    if (current != TEquals) throw new Exception("Expected '=' in let binding")
    advance()
    val value = parseExpression()
    Let(name, value)
  }
  
  private def parseIf(): Expr = {
    advance() // consume 'if'
    if (current != TLParen) throw new Exception("Expected '(' after 'if'")
    advance()
    val condition = parseExpression()
    if (current != TRParen) throw new Exception("Expected ')' after condition")
    advance()
    if (current != TKeyword("then")) throw new Exception("Expected 'then'")
    advance()
    val thenBranch = parseExpression()
    if (current != TKeyword("else")) throw new Exception("Expected 'else'")
    advance()
    val elseBranch = parseExpression()
    If(condition, thenBranch, elseBranch)
  }
  
  private def parseFunction(): Expr = {
    advance() // consume 'fn'
    if (current != TLParen) throw new Exception("Expected '(' after 'fn'")
    advance()
    val params = parseParameterList()
    if (current != TRParen) throw new Exception("Expected ')'")
    advance()
    if (current != TArrow) throw new Exception("Expected '=>'")
    advance()
    val body = parseExpression()
    Function(params, body)
  }
  
  private def parseParameterList(): List[String] = {
    var params = List[String]()
    if (current != TRParen) {
      current match {
        case TIdentifier(name) => params = params :+ name; advance()
        case _ => throw new Exception("Expected parameter name")
      }
      while (current == TComma) {
        advance()
        current match {
          case TIdentifier(name) => params = params :+ name; advance()
          case _ => throw new Exception("Expected parameter name")
        }
      }
    }
    params
  }
  
  private def parseComparison(): Expr = {
    var left = parseAdditive()
    while (current match {
      case TOperator(op) if op == "==" || op == "!=" || op == "<" || op == ">" || op == "<=" || op == ">=" => true
      case _ => false
    }) {
      val op = current.asInstanceOf[TOperator].op
      advance()
      val right = parseAdditive()
      left = BinOp(op, left, right)
    }
    left
  }
  
  private def parseAdditive(): Expr = {
    var left = parseMultiplicative()
    while (current match {
      case TOperator(op) if op == "+" || op == "-" => true
      case _ => false
    }) {
      val op = current.asInstanceOf[TOperator].op
      advance()
      val right = parseMultiplicative()
      left = BinOp(op, left, right)
    }
    left
  }
  
  private def parseMultiplicative(): Expr = {
    var left = parseCall()
    while (current match {
      case TOperator(op) if op == "*" || op == "/" => true
      case _ => false
    }) {
      val op = current.asInstanceOf[TOperator].op
      advance()
      val right = parseCall()
      left = BinOp(op, left, right)
    }
    left
  }
  
  private def parseCall(): Expr = {
    var expr = parsePrimary()
    while (current == TLParen) {
      advance()
      val args = parseArgumentList()
      if (current != TRParen) throw new Exception("Expected ')'")
      advance()
      expr = Call(expr, args)
    }
    expr
  }
  
  private def parseArgumentList(): List[Expr] = {
    var args = List[Expr]()
    if (current != TRParen) {
      args = args :+ parseExpression()
      while (current == TComma) {
        advance()
        args = args :+ parseExpression()
      }
    }
    args
  }
  
  private def parsePrimary(): Expr = current match {
    case TNumber(n) => advance(); NumLit(n)
    case TString(s) => advance(); StringLit(s)
    case TKeyword("true") => advance(); BoolLit(true)
    case TKeyword("false") => advance(); BoolLit(false)
    case TIdentifier(name) => advance(); Variable(name)
    case TLParen =>
      advance()
      val expr = parseExpression()
      if (current != TRParen) throw new Exception("Expected ')'")
      advance()
      expr
    case TLBracket =>
      advance()
      val elements = parseListElements()
      if (current != TRBracket) throw new Exception("Expected ']'")
      advance()
      ListExpr(elements)
    case _ => throw new Exception(s"Unexpected token: $current")
  }
  
  private def parseListElements(): List[Expr] = {
    var elements = List[Expr]()
    if (current != TRBracket) {
      elements = elements :+ parseExpression()
      while (current == TComma) {
        advance()
        elements = elements :+ parseExpression()
      }
    }
    elements
  }
}

// Runtime Values
sealed trait Value
case class NumValue(value: Double) extends Value
case class BoolValue(value: Boolean) extends Value
case class StringValue(value: String) extends Value
case class ListValue(elements: List[Value]) extends Value
case class FunctionValue(params: List[String], body: Expr, closure: Environment) extends Value

// Environment
case class Environment(bindings: Map[String, Value] = Map(), parent: Option[Environment] = None) {
  def get(name: String): Option[Value] = 
    bindings.get(name).orElse(parent.flatMap(_.get(name)))
  
  def set(name: String, value: Value): Environment = 
    copy(bindings = bindings + (name -> value))
}

// Interpreter
class Interpreter {
  def eval(expr: Expr, env: Environment): Try[Value] = Try {
    expr match {
      case NumLit(n) => NumValue(n)
      case BoolLit(b) => BoolValue(b)
      case StringLit(s) => StringValue(s)
      case Variable(name) => 
        env.get(name).getOrElse(throw new Exception(s"Undefined variable: $name"))
      case BinOp(op, left, right) =>
        val l = eval(left, env).get
        val r = eval(right, env).get
        evalBinOp(op, l, r)
      case If(condition, thenBranch, elseBranch) =>
        eval(condition, env).get match {
          case BoolValue(true) => eval(thenBranch, env).get
          case BoolValue(false) => eval(elseBranch, env).get
          case _ => throw new Exception("Condition must be boolean")
        }
      case Let(name, value) =>
        val v = eval(value, env).get
        NumValue(0) // Let is a statement, return dummy value
      case Function(params, body) =>
        FunctionValue(params, body, env)
      case Call(func, args) =>
        eval(func, env).get match {
          case FunctionValue(params, body, closure) =>
            if (params.length != args.length) 
              throw new Exception(s"Expected ${params.length} arguments, got ${args.length}")
            val argValues = args.map(arg => eval(arg, env).get)
            val newEnv = params.zip(argValues).foldLeft(Environment(parent = Some(closure))) {
              case (e, (param, value)) => e.set(param, value)
            }
            eval(body, newEnv).get
          case _ => throw new Exception("Not a function")
        }
      case ListExpr(elements) =>
        val values = elements.map(e => eval(e, env).get)
        ListValue(values)
    }
  }
  
  private def evalBinOp(op: String, left: Value, right: Value): Value = (op, left, right) match {
    case ("+", NumValue(l), NumValue(r)) => NumValue(l + r)
    case ("-", NumValue(l), NumValue(r)) => NumValue(l - r)
    case ("*", NumValue(l), NumValue(r)) => NumValue(l * r)
    case ("/", NumValue(l), NumValue(r)) => 
      if (r == 0) throw new Exception("Division by zero")
      NumValue(l / r)
    case ("==", NumValue(l), NumValue(r)) => BoolValue(l == r)
    case ("!=", NumValue(l), NumValue(r)) => BoolValue(l != r)
    case ("<", NumValue(l), NumValue(r)) => BoolValue(l < r)
    case (">", NumValue(l), NumValue(r)) => BoolValue(l > r)
    case ("<=", NumValue(l), NumValue(r)) => BoolValue(l <= r)
    case (">=", NumValue(l), NumValue(r)) => BoolValue(l >= r)
    case _ => throw new Exception(s"Invalid operation: $op on $left and $right")
  }
}

// REPL
object CompilerInterpreter {
  def main(args: Array[String]): Unit = {
    println("╔════════════════════════════════════════════════════════════╗")
    println("║     Functional Language Interpreter - REPL Mode           ║")
    println("╚════════════════════════════════════════════════════════════╝")
    println("\nLanguage features:")
    println("  - Variables: let x = 10")
    println("  - Functions: fn(x, y) => x + y")
    println("  - Arithmetic: +, -, *, /")
    println("  - Conditionals: if (x > 5) then 1 else 0")
    println("  - Lists: [1, 2, 3]")
    println("\nType 'exit' to quit\n")
    
    var env = Environment()
    val interpreter = new Interpreter()
    
    // Demo examples
    runDemo(interpreter, env)
    
    // Interactive REPL
    var continue = true
    while (continue) {
      print(">>> ")
      val input = StdIn.readLine()
      
      if (input == null || input.trim == "exit") {
        continue = false
      } else if (input.trim.nonEmpty) {
        val result = for {
          tokens <- Try(new Lexer(input).tokenize())
          ast <- new Parser(tokens).parse()
          value <- {
            ast match {
              case Let(name, expr) =>
                interpreter.eval(expr, env).map { v =>
                  env = env.set(name, v)
                  v
                }
              case _ =>
                interpreter.eval(ast, env)
            }
          }
        } yield value
        
        result match {
          case Success(value) => println(s"=> ${formatValue(value)}")
          case Failure(e) => println(s"Error: ${e.getMessage}")
        }
      }
    }
    
    println("\nGoodbye!")
  }
  
  private def runDemo(interpreter: Interpreter, initialEnv: Environment): Unit = {
    println("═══════════ Demo Examples ═══════════\n")
    
    val examples = List(
      ("10 + 20 * 3", initialEnv),
      ("if (5 > 3) then 100 else 200", initialEnv),
      ("let x = 42", initialEnv),
      ("[1, 2, 3, 4, 5]", initialEnv)
    )
    
    var env = initialEnv
    examples.foreach { case (code, _) =>
      println(s">>> $code")
      val result = for {
        tokens <- Try(new Lexer(code).tokenize())
        ast <- new Parser(tokens).parse()
        value <- {
          ast match {
            case Let(name, expr) =>
              interpreter.eval(expr, env).map { v =>
                env = env.set(name, v)
                v
              }
            case _ =>
              interpreter.eval(ast, env)
          }
        }
      } yield value
      
      result match {
        case Success(value) => println(s"=> ${formatValue(value)}\n")
        case Failure(e) => println(s"Error: ${e.getMessage}\n")
      }
    }
    
    println("═══════════ Interactive Mode ═══════════\n")
  }
  
  private def formatValue(value: Value): String = value match {
    case NumValue(n) => if (n == n.toInt) n.toInt.toString else n.toString
    case BoolValue(b) => b.toString
    case StringValue(s) => s"\"$s\""
    case ListValue(elements) => elements.map(formatValue).mkString("[", ", ", "]")
    case FunctionValue(params, _, _) => s"<function(${params.mkString(", ")})>"
  }
}

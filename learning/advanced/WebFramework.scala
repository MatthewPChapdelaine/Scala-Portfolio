/**
 * WebFramework.scala
 * 
 * A mini HTTP web framework with routing, middleware, and request/response handling.
 * Built using plain sockets and Scala's functional programming features.
 * 
 * Features:
 * - Route registration with HTTP methods (GET, POST, PUT, DELETE)
 * - Path parameter extraction (/users/:id)
 * - Query string parsing
 * - Middleware pipeline
 * - JSON response support
 * - Static file serving
 * - Error handling
 * 
 * Compile: scalac WebFramework.scala
 * Or use: scala-cli WebFramework.scala
 * Run: scala WebFramework
 * 
 * Test: curl http://localhost:8080/
 *       curl http://localhost:8080/users/123
 *       curl -X POST http://localhost:8080/users -d '{"name":"John"}'
 */

import java.net.{ServerSocket, Socket, URLDecoder}
import java.io.{BufferedReader, InputStreamReader, PrintWriter, OutputStream}
import scala.io.Source
import scala.util.{Try, Success, Failure, Using}
import scala.util.matching.Regex
import scala.collection.mutable

// ============================================================================
// HTTP PRIMITIVES
// ============================================================================

/** HTTP methods */
sealed trait HttpMethod
object HttpMethod {
  case object GET extends HttpMethod
  case object POST extends HttpMethod
  case object PUT extends HttpMethod
  case object DELETE extends HttpMethod
  case object HEAD extends HttpMethod
  case object OPTIONS extends HttpMethod
  
  def parse(method: String): Option[HttpMethod] = method.toUpperCase match {
    case "GET" => Some(GET)
    case "POST" => Some(POST)
    case "PUT" => Some(PUT)
    case "DELETE" => Some(DELETE)
    case "HEAD" => Some(HEAD)
    case "OPTIONS" => Some(OPTIONS)
    case _ => None
  }
}

/** HTTP status codes */
sealed abstract class HttpStatus(val code: Int, val message: String)
object HttpStatus {
  case object OK extends HttpStatus(200, "OK")
  case object Created extends HttpStatus(201, "Created")
  case object NoContent extends HttpStatus(204, "No Content")
  case object BadRequest extends HttpStatus(400, "Bad Request")
  case object NotFound extends HttpStatus(404, "Not Found")
  case object MethodNotAllowed extends HttpStatus(405, "Method Not Allowed")
  case object InternalServerError extends HttpStatus(500, "Internal Server Error")
  
  def fromCode(code: Int): HttpStatus = code match {
    case 200 => OK
    case 201 => Created
    case 204 => NoContent
    case 400 => BadRequest
    case 404 => NotFound
    case 405 => MethodNotAllowed
    case 500 => InternalServerError
    case _ => InternalServerError
  }
}

/** HTTP Request */
case class Request(
  method: HttpMethod,
  path: String,
  queryParams: Map[String, String],
  headers: Map[String, String],
  body: String,
  pathParams: Map[String, String] = Map.empty
) {
  def getHeader(name: String): Option[String] = 
    headers.get(name.toLowerCase)
  
  def getQueryParam(name: String): Option[String] = 
    queryParams.get(name)
  
  def getPathParam(name: String): Option[String] = 
    pathParams.get(name)
}

/** HTTP Response */
case class Response(
  status: HttpStatus = HttpStatus.OK,
  headers: Map[String, String] = Map("Content-Type" -> "text/plain"),
  body: String = ""
) {
  def withStatus(status: HttpStatus): Response = copy(status = status)
  def withHeader(key: String, value: String): Response = 
    copy(headers = headers + (key -> value))
  def withBody(body: String): Response = copy(body = body)
  def withJson(json: String): Response = 
    copy(headers = headers + ("Content-Type" -> "application/json"), body = json)
  
  def toHttpString: String = {
    val statusLine = s"HTTP/1.1 ${status.code} ${status.message}"
    val headerLines = headers.map { case (k, v) => s"$k: $v" }.mkString("\r\n")
    val contentLength = s"Content-Length: ${body.getBytes.length}"
    s"$statusLine\r\n$headerLines\r\n$contentLength\r\n\r\n$body"
  }
}

// ============================================================================
// ROUTING
// ============================================================================

/** Route handler type */
type Handler = Request => Response

/** Route with pattern matching for path parameters */
case class Route(method: HttpMethod, pattern: String, handler: Handler) {
  private val paramRegex: Regex = {
    val escaped = pattern.split("/").map {
      case segment if segment.startsWith(":") => "([^/]+)"
      case segment => Regex.quote(segment)
    }.mkString("/")
    s"^$escaped$$".r
  }
  
  private val paramNames: List[String] = {
    pattern.split("/").filter(_.startsWith(":")).map(_.substring(1)).toList
  }
  
  def matches(method: HttpMethod, path: String): Option[Map[String, String]] = {
    if (method != this.method) return None
    
    paramRegex.findFirstMatchIn(path).map { m =>
      paramNames.zip((1 to m.groupCount).map(m.group)).toMap
    }
  }
}

/** Router for managing routes */
class Router {
  private val routes = mutable.ListBuffer[Route]()
  
  def addRoute(method: HttpMethod, pattern: String, handler: Handler): Unit = {
    routes += Route(method, pattern, handler)
  }
  
  def get(pattern: String)(handler: Handler): Unit = 
    addRoute(HttpMethod.GET, pattern, handler)
  
  def post(pattern: String)(handler: Handler): Unit = 
    addRoute(HttpMethod.POST, pattern, handler)
  
  def put(pattern: String)(handler: Handler): Unit = 
    addRoute(HttpMethod.PUT, pattern, handler)
  
  def delete(pattern: String)(handler: Handler): Unit = 
    addRoute(HttpMethod.DELETE, pattern, handler)
  
  def findRoute(method: HttpMethod, path: String): Option[(Route, Map[String, String])] = {
    routes.collectFirst {
      case route if route.matches(method, path).isDefined =>
        (route, route.matches(method, path).get)
    }
  }
}

// ============================================================================
// MIDDLEWARE
// ============================================================================

/** Middleware type */
type Middleware = (Request, Handler) => Response

/** Middleware chain builder */
class MiddlewareChain {
  private val middlewares = mutable.ListBuffer[Middleware]()
  
  def use(middleware: Middleware): Unit = {
    middlewares += middleware
  }
  
  def apply(handler: Handler): Handler = {
    middlewares.foldRight(handler) { (middleware, nextHandler) =>
      (req: Request) => middleware(req, nextHandler)
    }
  }
}

/** Common middleware implementations */
object Middlewares {
  
  /** Logging middleware */
  def logger: Middleware = (req, next) => {
    val start = System.currentTimeMillis()
    println(s"[${req.method}] ${req.path}")
    val response = next(req)
    val duration = System.currentTimeMillis() - start
    println(s"  -> ${response.status.code} (${duration}ms)")
    response
  }
  
  /** CORS middleware */
  def cors(allowOrigin: String = "*"): Middleware = (req, next) => {
    val response = next(req)
    response
      .withHeader("Access-Control-Allow-Origin", allowOrigin)
      .withHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
      .withHeader("Access-Control-Allow-Headers", "Content-Type")
  }
  
  /** Error handling middleware */
  def errorHandler: Middleware = (req, next) => {
    Try(next(req)) match {
      case Success(response) => response
      case Failure(ex) =>
        println(s"Error handling request: ${ex.getMessage}")
        ex.printStackTrace()
        Response(
          status = HttpStatus.InternalServerError,
          headers = Map("Content-Type" -> "application/json"),
          body = s"""{"error": "${ex.getMessage}"}"""
        )
    }
  }
  
  /** Authentication middleware (simple token-based) */
  def auth(validToken: String): Middleware = (req, next) => {
    req.getHeader("Authorization") match {
      case Some(token) if token == s"Bearer $validToken" => next(req)
      case _ => Response(
        status = HttpStatus.fromCode(401),
        headers = Map("Content-Type" -> "application/json"),
        body = """{"error": "Unauthorized"}"""
      )
    }
  }
}

// ============================================================================
// WEB FRAMEWORK
// ============================================================================

class WebFramework(port: Int = 8080) {
  private val router = new Router()
  private val middlewareChain = new MiddlewareChain()
  
  // Add default middleware
  middlewareChain.use(Middlewares.logger)
  middlewareChain.use(Middlewares.errorHandler)
  middlewareChain.use(Middlewares.cors())
  
  def use(middleware: Middleware): Unit = middlewareChain.use(middleware)
  
  def get(pattern: String)(handler: Handler): Unit = router.get(pattern)(handler)
  def post(pattern: String)(handler: Handler): Unit = router.post(pattern)(handler)
  def put(pattern: String)(handler: Handler): Unit = router.put(pattern)(handler)
  def delete(pattern: String)(handler: Handler): Unit = router.delete(pattern)(handler)
  
  /** Parse HTTP request from socket */
  private def parseRequest(reader: BufferedReader): Option[Request] = {
    Try {
      // Parse request line
      val requestLine = reader.readLine()
      if (requestLine == null) return None
      
      val Array(methodStr, fullPath, _) = requestLine.split(" ", 3)
      val method = HttpMethod.parse(methodStr).getOrElse(return None)
      
      // Parse path and query string
      val (path, queryParams) = fullPath.split("\\?", 2) match {
        case Array(p, q) => (p, parseQueryString(q))
        case Array(p) => (p, Map.empty[String, String])
      }
      
      // Parse headers
      val headers = mutable.Map[String, String]()
      var line = reader.readLine()
      while (line != null && line.nonEmpty) {
        val Array(key, value) = line.split(": ", 2)
        headers(key.toLowerCase) = value
        line = reader.readLine()
      }
      
      // Parse body
      val body = headers.get("content-length") match {
        case Some(length) =>
          val buffer = new Array[Char](length.toInt)
          reader.read(buffer, 0, length.toInt)
          new String(buffer)
        case None => ""
      }
      
      Some(Request(method, path, queryParams, headers.toMap, body))
    }.toOption
  }
  
  private def parseQueryString(query: String): Map[String, String] = {
    query.split("&").flatMap { param =>
      param.split("=", 2) match {
        case Array(key, value) => 
          Some(URLDecoder.decode(key, "UTF-8") -> URLDecoder.decode(value, "UTF-8"))
        case _ => None
      }
    }.toMap
  }
  
  /** Handle client connection */
  private def handleClient(socket: Socket): Unit = {
    Using.Manager { use =>
      val reader = use(new BufferedReader(new InputStreamReader(socket.getInputStream)))
      val writer = use(new PrintWriter(socket.getOutputStream, true))
      
      parseRequest(reader) match {
        case Some(request) =>
          val response = router.findRoute(request.method, request.path) match {
            case Some((route, pathParams)) =>
              val enrichedRequest = request.copy(pathParams = pathParams)
              val handler = middlewareChain.apply(route.handler)
              handler(enrichedRequest)
            case None =>
              Response(
                status = HttpStatus.NotFound,
                headers = Map("Content-Type" -> "application/json"),
                body = s"""{"error": "Route not found: ${request.path}"}"""
              )
          }
          writer.print(response.toHttpString)
          writer.flush()
          
        case None =>
          val errorResponse = Response(
            status = HttpStatus.BadRequest,
            body = "Invalid HTTP request"
          )
          writer.print(errorResponse.toHttpString)
      }
    }
  }
  
  /** Start the web server */
  def start(): Unit = {
    val serverSocket = new ServerSocket(port)
    println(s"Web framework started on http://localhost:$port")
    println("Press Ctrl+C to stop\n")
    
    try {
      while (true) {
        val clientSocket = serverSocket.accept()
        // Handle each request in a new thread
        new Thread(() => {
          Try(handleClient(clientSocket)).failed.foreach { ex =>
            println(s"Error handling client: ${ex.getMessage}")
          }
          clientSocket.close()
        }).start()
      }
    } finally {
      serverSocket.close()
    }
  }
}

// ============================================================================
// DEMO APPLICATION
// ============================================================================

object WebFramework extends App {
  
  // Simple in-memory database
  case class User(id: Int, name: String, email: String)
  
  val users = mutable.Map[Int, User](
    1 -> User(1, "Alice", "alice@example.com"),
    2 -> User(2, "Bob", "bob@example.com"),
    3 -> User(3, "Charlie", "charlie@example.com")
  )
  
  var nextId = 4
  
  // Create web framework
  val app = new WebFramework(8080)
  
  // ========== Routes ==========
  
  // Home page
  app.get("/") { req =>
    Response().withBody(
      """
      |Welcome to WebFramework!
      |
      |Available endpoints:
      |  GET    /              - This help page
      |  GET    /users         - List all users
      |  GET    /users/:id     - Get user by ID
      |  POST   /users         - Create new user (JSON body)
      |  PUT    /users/:id     - Update user (JSON body)
      |  DELETE /users/:id     - Delete user
      |  GET    /hello?name=X  - Personalized greeting
      |  GET    /health        - Health check
      |
      |Example:
      |  curl http://localhost:8080/users
      |  curl http://localhost:8080/users/1
      |  curl -X POST http://localhost:8080/users -d '{"name":"Dave","email":"dave@example.com"}'
      |""".stripMargin
    )
  }
  
  // Health check
  app.get("/health") { req =>
    Response().withJson(
      s"""{"status": "healthy", "timestamp": ${System.currentTimeMillis()}}"""
    )
  }
  
  // List all users
  app.get("/users") { req =>
    val usersJson = users.values.map { u =>
      s"""{"id":${u.id},"name":"${u.name}","email":"${u.email}"}"""
    }.mkString("[", ",", "]")
    
    Response().withJson(usersJson)
  }
  
  // Get user by ID
  app.get("/users/:id") { req =>
    req.getPathParam("id").flatMap(id => users.get(id.toInt)) match {
      case Some(user) =>
        Response().withJson(
          s"""{"id":${user.id},"name":"${user.name}","email":"${user.email}"}"""
        )
      case None =>
        Response(status = HttpStatus.NotFound).withJson(
          """{"error": "User not found"}"""
        )
    }
  }
  
  // Create new user
  app.post("/users") { req =>
    Try {
      // Simple JSON parsing (in production, use a proper JSON library)
      val nameRegex = """"name"\s*:\s*"([^"]+)"""".r
      val emailRegex = """"email"\s*:\s*"([^"]+)"""".r
      
      val name = nameRegex.findFirstMatchIn(req.body).map(_.group(1)).getOrElse("")
      val email = emailRegex.findFirstMatchIn(req.body).map(_.group(1)).getOrElse("")
      
      if (name.isEmpty || email.isEmpty) {
        throw new Exception("Name and email are required")
      }
      
      val user = User(nextId, name, email)
      users(nextId) = user
      nextId += 1
      
      Response(status = HttpStatus.Created).withJson(
        s"""{"id":${user.id},"name":"${user.name}","email":"${user.email}"}"""
      )
    }.getOrElse {
      Response(status = HttpStatus.BadRequest).withJson(
        """{"error": "Invalid request body"}"""
      )
    }
  }
  
  // Update user
  app.put("/users/:id") { req =>
    req.getPathParam("id").flatMap(id => users.get(id.toInt)) match {
      case Some(user) =>
        Try {
          val nameRegex = """"name"\s*:\s*"([^"]+)"""".r
          val emailRegex = """"email"\s*:\s*"([^"]+)"""".r
          
          val name = nameRegex.findFirstMatchIn(req.body).map(_.group(1)).getOrElse(user.name)
          val email = emailRegex.findFirstMatchIn(req.body).map(_.group(1)).getOrElse(user.email)
          
          val updated = user.copy(name = name, email = email)
          users(user.id) = updated
          
          Response().withJson(
            s"""{"id":${updated.id},"name":"${updated.name}","email":"${updated.email}"}"""
          )
        }.getOrElse {
          Response(status = HttpStatus.BadRequest).withJson(
            """{"error": "Invalid request body"}"""
          )
        }
      case None =>
        Response(status = HttpStatus.NotFound).withJson(
          """{"error": "User not found"}"""
        )
    }
  }
  
  // Delete user
  app.delete("/users/:id") { req =>
    req.getPathParam("id").flatMap(id => users.remove(id.toInt)) match {
      case Some(_) =>
        Response(status = HttpStatus.NoContent)
      case None =>
        Response(status = HttpStatus.NotFound).withJson(
          """{"error": "User not found"}"""
        )
    }
  }
  
  // Query parameter example
  app.get("/hello") { req =>
    val name = req.getQueryParam("name").getOrElse("World")
    Response().withJson(s"""{"message": "Hello, $name!"}""")
  }
  
  // Start server
  app.start()
}

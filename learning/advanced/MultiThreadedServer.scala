/**
 * MultiThreadedServer.scala
 * 
 * A concurrent TCP server implementation using Scala Futures and thread pools.
 * Demonstrates non-blocking I/O, connection pooling, and concurrent request handling.
 * 
 * Compile: scalac MultiThreadedServer.scala
 * Or use: scala-cli MultiThreadedServer.scala
 * Run: scala MultiThreadedServer
 * 
 * Test with: telnet localhost 8080
 * Or: echo "Hello Server" | nc localhost 8080
 */

import java.net.{ServerSocket, Socket}
import java.io.{BufferedReader, InputStreamReader, PrintWriter}
import scala.concurrent.{Future, ExecutionContext, Await, Promise}
import scala.concurrent.duration._
import scala.util.{Try, Success, Failure, Using}
import java.util.concurrent.{Executors, ThreadPoolExecutor, TimeUnit}
import scala.collection.mutable

/** Configuration for the server */
case class ServerConfig(
  port: Int = 8080,
  threadPoolSize: Int = 10,
  maxConnections: Int = 100,
  timeout: Duration = 30.seconds
)

/** Represents a client connection */
case class Connection(socket: Socket, id: Long) {
  def remoteAddress: String = socket.getInetAddress.getHostAddress
  def isConnected: Boolean = socket.isConnected && !socket.isClosed
}

/** Request received from client */
case class Request(connection: Connection, data: String, timestamp: Long = System.currentTimeMillis())

/** Response to send back to client */
case class Response(status: String, message: String, data: Option[String] = None) {
  def format: String = {
    val dataStr = data.map(d => s"\nData: $d").getOrElse("")
    s"Status: $status\nMessage: $message$dataStr\n---END---\n"
  }
}

/** Handler for processing requests */
trait RequestHandler {
  def handle(request: Request): Response
}

/** Echo handler - returns the received data */
class EchoHandler extends RequestHandler {
  override def handle(request: Request): Response = {
    Response("OK", "Echo response", Some(request.data))
  }
}

/** Command handler - processes commands */
class CommandHandler extends RequestHandler {
  private val commands = Map(
    "TIME" -> (() => Response("OK", "Current time", Some(System.currentTimeMillis().toString))),
    "PING" -> (() => Response("OK", "PONG", None)),
    "HELP" -> (() => Response("OK", "Available commands: TIME, PING, HELP, STATS, QUIT", None))
  )
  
  override def handle(request: Request): Response = {
    val cmd = request.data.trim.toUpperCase
    commands.get(cmd) match {
      case Some(handler) => handler()
      case None => 
        if (cmd.startsWith("ECHO ")) {
          Response("OK", "Echo", Some(cmd.substring(5)))
        } else {
          Response("ERROR", s"Unknown command: $cmd", Some("Type HELP for available commands"))
        }
    }
  }
}

/** Statistics tracker for monitoring server performance */
class ServerStats {
  private val stats = mutable.Map[String, Long](
    "totalConnections" -> 0L,
    "activeConnections" -> 0L,
    "totalRequests" -> 0L,
    "errorCount" -> 0L
  )
  
  def increment(key: String): Unit = synchronized {
    stats(key) = stats.getOrElse(key, 0L) + 1
  }
  
  def decrement(key: String): Unit = synchronized {
    stats(key) = stats.getOrElse(key, 0L) - 1
  }
  
  def get(key: String): Long = synchronized {
    stats.getOrElse(key, 0L)
  }
  
  def getAll: Map[String, Long] = synchronized {
    stats.toMap
  }
  
  def format: String = {
    val all = getAll
    s"""
    |Server Statistics:
    |  Total Connections: ${all("totalConnections")}
    |  Active Connections: ${all("activeConnections")}
    |  Total Requests: ${all("totalRequests")}
    |  Errors: ${all("errorCount")}
    """.stripMargin
  }
}

/** Multi-threaded TCP Server */
class MultiThreadedServer(config: ServerConfig, handler: RequestHandler) {
  
  private val threadPool = Executors.newFixedThreadPool(config.threadPoolSize)
  implicit private val ec: ExecutionContext = ExecutionContext.fromExecutor(threadPool)
  
  private val stats = new ServerStats()
  private var serverSocket: Option[ServerSocket] = None
  @volatile private var running = false
  private var connectionIdCounter = 0L
  
  /** Start the server */
  def start(): Unit = {
    if (running) {
      println("Server is already running")
      return
    }
    
    try {
      serverSocket = Some(new ServerSocket(config.port))
      running = true
      
      println(s"Server started on port ${config.port}")
      println(s"Thread pool size: ${config.threadPoolSize}")
      println(s"Max connections: ${config.maxConnections}")
      println("Waiting for connections...\n")
      
      while (running) {
        Try {
          val socket = serverSocket.get.accept()
          handleConnection(socket)
        } match {
          case Success(_) => // Connection handled
          case Failure(ex) if running => 
            println(s"Error accepting connection: ${ex.getMessage}")
            stats.increment("errorCount")
          case Failure(_) => // Server stopped, ignore
        }
      }
    } catch {
      case ex: Exception =>
        println(s"Server error: ${ex.getMessage}")
        stop()
    }
  }
  
  /** Handle a new connection asynchronously */
  private def handleConnection(socket: Socket): Unit = {
    if (stats.get("activeConnections") >= config.maxConnections) {
      println(s"Max connections reached, rejecting connection from ${socket.getInetAddress}")
      socket.close()
      return
    }
    
    connectionIdCounter += 1
    val connection = Connection(socket, connectionIdCounter)
    stats.increment("totalConnections")
    stats.increment("activeConnections")
    
    println(s"[${connection.id}] New connection from ${connection.remoteAddress}")
    
    // Handle connection in thread pool
    Future {
      handleClient(connection)
    }.onComplete {
      case Success(_) => 
        println(s"[${connection.id}] Connection closed normally")
      case Failure(ex) => 
        println(s"[${connection.id}] Connection error: ${ex.getMessage}")
        stats.increment("errorCount")
    }
  }
  
  /** Handle client communication */
  private def handleClient(connection: Connection): Unit = {
    try {
      Using.Manager { use =>
        val in = use(new BufferedReader(new InputStreamReader(connection.socket.getInputStream)))
        val out = use(new PrintWriter(connection.socket.getOutputStream, true))
        
        // Send welcome message
        out.println("Welcome to MultiThreadedServer!")
        out.println("Type HELP for available commands, QUIT to exit\n")
        
        var continue = true
        while (continue && connection.isConnected) {
          Option(in.readLine()) match {
            case Some(line) if line.trim.nonEmpty =>
              val request = Request(connection, line)
              stats.increment("totalRequests")
              
              println(s"[${connection.id}] Received: $line")
              
              if (line.trim.equalsIgnoreCase("QUIT")) {
                out.println("Goodbye!")
                continue = false
              } else if (line.trim.equalsIgnoreCase("STATS")) {
                out.println(stats.format)
              } else {
                val response = handler.handle(request)
                out.println(response.format)
              }
              
            case Some(_) => // Empty line, ignore
            case None => continue = false // Client disconnected
          }
        }
      }.get // Extract result from Using
      
    } catch {
      case ex: Exception =>
        println(s"[${connection.id}] Error handling client: ${ex.getMessage}")
        stats.increment("errorCount")
    } finally {
      Try(connection.socket.close())
      stats.decrement("activeConnections")
    }
  }
  
  /** Stop the server */
  def stop(): Unit = {
    if (!running) return
    
    println("\nStopping server...")
    running = false
    
    serverSocket.foreach { socket =>
      Try(socket.close())
    }
    
    threadPool.shutdown()
    try {
      if (!threadPool.awaitTermination(10, TimeUnit.SECONDS)) {
        threadPool.shutdownNow()
      }
    } catch {
      case _: InterruptedException =>
        threadPool.shutdownNow()
    }
    
    println("Server stopped")
    println(stats.format)
  }
}

/** Main application */
object MultiThreadedServer extends App {
  
  // Parse command line arguments
  val config = args.headOption.map(_.toInt) match {
    case Some(port) => ServerConfig(port = port)
    case None => ServerConfig()
  }
  
  // Use command handler for interactive commands
  val handler = new CommandHandler()
  val server = new MultiThreadedServer(config, handler)
  
  // Setup shutdown hook
  Runtime.getRuntime.addShutdownHook(new Thread(() => {
    server.stop()
  }))
  
  // Start server
  try {
    server.start()
  } catch {
    case ex: Exception =>
      println(s"Failed to start server: ${ex.getMessage}")
      System.exit(1)
  }
}

/**
 * Client example for testing
 * 
 * Usage:
 * scala MultiThreadedServer &
 * scala TestClient
 */
object TestClient extends App {
  
  def testConnection(port: Int = 8080): Unit = {
    Using(new Socket("localhost", port)) { socket =>
      Using.Manager { use =>
        val out = use(new PrintWriter(socket.getOutputStream, true))
        val in = use(new BufferedReader(new InputStreamReader(socket.getInputStream)))
        
        // Read welcome messages
        println(in.readLine())
        println(in.readLine())
        println()
        
        // Test commands
        val commands = List("PING", "TIME", "ECHO Hello World", "STATS", "HELP", "QUIT")
        
        for (cmd <- commands) {
          println(s"Sending: $cmd")
          out.println(cmd)
          
          // Read response until end marker
          var line = in.readLine()
          while (line != null && !line.contains("---END---")) {
            println(s"  $line")
            line = in.readLine()
          }
          println()
        }
      }
    } match {
      case Success(_) => println("Test completed successfully")
      case Failure(ex) => println(s"Test failed: ${ex.getMessage}")
    }
  }
  
  println("Testing MultiThreadedServer...")
  testConnection()
}

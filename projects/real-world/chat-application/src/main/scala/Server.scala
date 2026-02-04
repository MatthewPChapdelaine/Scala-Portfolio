import akka.actor.typed.ActorSystem
import akka.actor.typed.scaladsl.Behaviors
import akka.http.scaladsl.Http
import akka.http.scaladsl.model._
import akka.http.scaladsl.server.Directives._
import akka.http.scaladsl.model.ws.{Message, TextMessage}
import akka.stream.scaladsl.Flow
import akka.util.Timeout
import scala.concurrent.duration._
import scala.io.Source
import slick.jdbc.SQLiteProfile.api._
import actors.RoomManager
import services._
import de.heikoseeberger.akkahttpcirce.FailFastCirceSupport._
import io.circe.generic.auto._

object Server extends App {
  
  implicit val system: ActorSystem[Nothing] = ActorSystem(Behaviors.empty, "chat-system")
  implicit val ec = system.executionContext
  implicit val timeout: Timeout = 3.seconds
  
  // Initialize database
  val db = Database.forConfig("sqlite")
  val setup = db.run(DBIO.seq(
    models.Schema.users.schema.createIfNotExists,
    models.Schema.rooms.schema.createIfNotExists,
    models.Schema.messages.schema.createIfNotExists
  ))
  
  setup.onComplete { _ =>
    println("Database initialized")
  }
  
  // Create actor system
  val roomManager = system.systemActorOf(RoomManager(), "room-manager")
  val messageRepository = new MessageRepository(db)
  val userRepository = new UserRepository(db)
  val chatService = new ChatService(roomManager, messageRepository)
  
  // Load client HTML
  val clientHtml = Source.fromResource("client.html").mkString
  
  // Routes
  val routes = concat(
    path("") {
      get {
        complete(HttpEntity(ContentTypes.`text/html(UTF-8)`, clientHtml))
      }
    },
    path("ws") {
      parameter("username") { username =>
        handleWebSocketMessages(websocketFlow(username))
      }
    },
    path("api" / "rooms") {
      get {
        complete(chatService.listRooms())
      }
    },
    path("api" / "rooms") {
      post {
        entity(as[CreateRoomRequest]) { request =>
          complete(chatService.createRoom(request.name, request.description).map { roomId =>
            CreateRoomResponse(roomId)
          })
        }
      }
    },
    path("api" / "rooms" / LongNumber / "history") { roomId =>
      get {
        complete(chatService.getRoomHistory(roomId))
      }
    }
  )
  
  def websocketFlow(username: String): Flow[Message, Message, Any] = {
    Flow[Message]
      .collect {
        case TextMessage.Strict(text) => text
      }
      .via(chatService.createWebSocketFlow(username))
      .map(text => TextMessage(text))
  }
  
  // Start server
  val bindingFuture = Http().newServerAt("0.0.0.0", 8080).bind(routes)
  
  bindingFuture.onComplete {
    case scala.util.Success(binding) =>
      println(s"Chat server online at http://localhost:8080/")
      println(s"WebSocket endpoint: ws://localhost:8080/ws?username=<username>")
    case scala.util.Failure(ex) =>
      println(s"Failed to bind HTTP server: ${ex.getMessage}")
      system.terminate()
  }
  
  sys.addShutdownHook {
    bindingFuture
      .flatMap(_.unbind())
      .onComplete(_ => system.terminate())
  }
}

case class CreateRoomRequest(name: String, description: String)
case class CreateRoomResponse(roomId: Long)

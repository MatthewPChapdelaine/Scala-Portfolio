import cats.effect._
import com.comcast.ip4s._
import org.http4s.ember.server.EmberServerBuilder
import slick.jdbc.SQLiteProfile.api._
import scala.concurrent.ExecutionContext
import services._
import routes._
import models.Schema
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

object Main extends IOApp {
  
  implicit val logger: Logger[IO] = Slf4jLogger.getLogger[IO]
  
  def run(args: List[String]): IO[ExitCode] = {
    implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.global
    
    val db = Database.forConfig("sqlite")
    
    val userService = new UserService(db)
    val sessionService = new SessionService(db)
    val postService = new PostService(db)
    val commentService = new CommentService(db)
    val markdownService = new MarkdownService
    
    val blogRoutes = new BlogRoutes(
      userService,
      sessionService,
      postService,
      commentService,
      markdownService
    )
    
    val initDb = IO.fromFuture(IO {
      db.run(DBIO.seq(
        Schema.users.schema.createIfNotExists,
        Schema.sessions.schema.createIfNotExists,
        Schema.posts.schema.createIfNotExists,
        Schema.comments.schema.createIfNotExists
      ))
    }).flatMap { _ =>
      logger.info("Database initialized successfully")
    }
    
    val server = EmberServerBuilder
      .default[IO]
      .withHost(ipv4"0.0.0.0")
      .withPort(port"8080")
      .withHttpApp(blogRoutes.routes.orNotFound)
      .build
    
    for {
      _ <- initDb
      _ <- logger.info("Starting Blog Engine server on http://localhost:8080")
      _ <- server.useForever
    } yield ExitCode.Success
  }
}

package routes

import cats.effect._
import cats.implicits._
import org.http4s._
import org.http4s.dsl.io._
import org.http4s.headers._
import org.http4s.implicits._
import io.circe.generic.auto._
import io.circe.syntax._
import org.http4s.circe._
import org.http4s.circe.CirceEntityCodec._
import services._
import models._
import views.Templates

class BlogRoutes(
  userService: UserService,
  sessionService: SessionService,
  postService: PostService,
  commentService: CommentService,
  markdownService: MarkdownService
) {
  
  private def getSessionUser(request: Request[IO]): IO[Option[User]] = {
    request.cookies.find(_.name == "session_id") match {
      case Some(cookie) =>
        sessionService.getSession(cookie.content).flatMap {
          case Some(session) => userService.getUserById(session.userId)
          case None => IO.pure(None)
        }
      case None => IO.pure(None)
    }
  }
  
  private def requireAuth(request: Request[IO])(f: User => IO[Response[IO]]): IO[Response[IO]] = {
    getSessionUser(request).flatMap {
      case Some(user) => f(user)
      case None => SeeOther(Location(Uri.unsafeFromString("/login")))
    }
  }
  
  // Public routes
  val publicRoutes = HttpRoutes.of[IO] {
    case GET -> Root =>
      postService.listPosts().flatMap { posts =>
        Ok(Templates.homePage(posts), `Content-Type`(MediaType.text.html))
      }
    
    case GET -> Root / "posts" / slug =>
      postService.getPostBySlug(slug).flatMap {
        case Some(pwa) =>
          commentService.getCommentsByPost(pwa.post.id).flatMap { comments =>
            val renderedContent = markdownService.renderMarkdown(pwa.post.content)
            Ok(Templates.postPage(pwa, comments, None, renderedContent), `Content-Type`(MediaType.text.html))
          }
        case None => NotFound("Post not found")
      }
    
    case GET -> Root / "login" =>
      Ok(Templates.loginPage(), `Content-Type`(MediaType.text.html))
    
    case req @ POST -> Root / "login" =>
      req.decode[UrlForm] { form =>
        val username = form.getFirst("username").getOrElse("")
        val password = form.getFirst("password").getOrElse("")
        
        userService.authenticate(UserLogin(username, password)).flatMap {
          case Some(user) =>
            sessionService.createSession(user.id).flatMap { session =>
              SeeOther(Location(Uri.unsafeFromString("/")))
                .map(_.addCookie(ResponseCookie("session_id", session.id, path = Some("/"), httpOnly = true)))
            }
          case None =>
            Ok(Templates.loginPage(Some("Invalid username or password")), `Content-Type`(MediaType.text.html))
        }
      }
    
    case GET -> Root / "register" =>
      Ok(Templates.registerPage(), `Content-Type`(MediaType.text.html))
    
    case req @ POST -> Root / "register" =>
      req.decode[UrlForm] { form =>
        val username = form.getFirst("username").getOrElse("")
        val email = form.getFirst("email").getOrElse("")
        val password = form.getFirst("password").getOrElse("")
        
        userService.createUser(UserCreate(username, email, password)).flatMap {
          case Right(user) =>
            sessionService.createSession(user.id).flatMap { session =>
              SeeOther(Location(Uri.unsafeFromString("/")))
                .map(_.addCookie(ResponseCookie("session_id", session.id, path = Some("/"), httpOnly = true)))
            }
          case Left(error) =>
            Ok(Templates.registerPage(Some(error)), `Content-Type`(MediaType.text.html))
        }
      }
    
    case GET -> Root / "logout" =>
      SeeOther(Location(Uri.unsafeFromString("/")))
        .map(_.removeCookie("session_id"))
  }
  
  // Authenticated routes
  val authRoutes = HttpRoutes.of[IO] {
    case req @ GET -> Root / "posts" / "new" =>
      requireAuth(req) { user =>
        Ok(Templates.newPostPage(user), `Content-Type`(MediaType.text.html))
      }
    
    case req @ POST -> Root / "posts" =>
      requireAuth(req) { user =>
        req.decode[UrlForm] { form =>
          val title = form.getFirst("title").getOrElse("")
          val content = form.getFirst("content").getOrElse("")
          val excerpt = form.getFirst("excerpt")
          val published = form.getFirst("published").contains("true")
          
          postService.createPost(user.id, PostCreate(title, content, excerpt, published)).flatMap { post =>
            SeeOther(Location(Uri.unsafeFromString(s"/posts/${post.slug}")))
          }
        }
      }
    
    case req @ POST -> Root / "posts" / slug / "comments" =>
      requireAuth(req) { user =>
        req.decode[UrlForm] { form =>
          val content = form.getFirst("content").getOrElse("")
          
          postService.getPostBySlug(slug).flatMap {
            case Some(pwa) =>
              commentService.createComment(user.id, CommentCreate(pwa.post.id, content)).flatMap { _ =>
                SeeOther(Location(Uri.unsafeFromString(s"/posts/$slug")))
              }
            case None => NotFound("Post not found")
          }
        }
      }
  }
  
  // API routes
  val apiRoutes = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "posts" =>
      postService.listPosts().flatMap { posts =>
        Ok(posts.map(_.post).asJson)
      }
    
    case GET -> Root / "api" / "posts" / slug =>
      postService.getPostBySlug(slug).flatMap {
        case Some(pwa) => Ok(pwa.post.asJson)
        case None => NotFound("Post not found")
      }
    
    case req @ POST -> Root / "api" / "posts" =>
      requireAuth(req) { user =>
        req.as[PostCreate].flatMap { postCreate =>
          postService.createPost(user.id, postCreate).flatMap { post =>
            Created(post.asJson)
          }
        }
      }
    
    case GET -> Root / "api" / "posts" / LongVar(postId) / "comments" =>
      commentService.getCommentsByPost(postId).flatMap { comments =>
        Ok(comments.map(_._1).asJson)
      }
  }
  
  val routes: HttpRoutes[IO] = publicRoutes <+> authRoutes <+> apiRoutes
}

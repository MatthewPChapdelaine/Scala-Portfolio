package services

import cats.effect._
import models._
import slick.jdbc.SQLiteProfile.api._
import java.time.Instant
import scala.concurrent.ExecutionContext

class CommentService(db: Database)(implicit ec: ExecutionContext) {
  
  def createComment(userId: Long, commentCreate: CommentCreate): IO[Comment] = IO {
    Comment(
      id = 0L,
      postId = commentCreate.postId,
      authorId = userId,
      content = commentCreate.content,
      createdAt = Instant.now()
    )
  }.flatMap { comment =>
    IO.fromFuture(IO(
      db.run(
        (Schema.comments returning Schema.comments.map(_.id) into ((comment, id) => comment.copy(id = id))) += comment
      )
    )).flatten
  }
  
  def getCommentsByPost(postId: Long): IO[Seq[(Comment, User)]] = IO.fromFuture(IO {
    val query = for {
      comment <- Schema.comments.filter(_.postId === postId).sortBy(_.createdAt.asc)
      author <- Schema.users.filter(_.id === comment.authorId)
    } yield (comment, author)
    
    db.run(query.result)
  }).flatten
  
  def deleteComment(commentId: Long, userId: Long, isAdmin: Boolean = false): IO[Boolean] = {
    IO.fromFuture(IO {
      val query = if (isAdmin) {
        Schema.comments.filter(_.id === commentId)
      } else {
        Schema.comments.filter(c => c.id === commentId && c.authorId === userId)
      }
      db.run(query.delete).map(_ > 0)
    }).flatten
  }
  
  def getCommentCount(postId: Long): IO[Int] = IO.fromFuture(IO {
    db.run(Schema.comments.filter(_.postId === postId).length.result)
  }).flatten
}

class MarkdownService {
  import org.commonmark.parser.Parser
  import org.commonmark.renderer.html.HtmlRenderer
  
  private val parser = Parser.builder().build()
  private val renderer = HtmlRenderer.builder().build()
  
  def renderMarkdown(markdown: String): String = {
    val document = parser.parse(markdown)
    renderer.render(document)
  }
}

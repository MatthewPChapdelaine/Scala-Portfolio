package services

import cats.effect._
import models._
import slick.jdbc.SQLiteProfile.api._
import java.time.Instant
import scala.concurrent.ExecutionContext

class PostService(db: Database)(implicit ec: ExecutionContext) {
  
  private def generateSlug(title: String): String = {
    title.toLowerCase
      .replaceAll("[^a-z0-9\\s-]", "")
      .replaceAll("\\s+", "-")
      .replaceAll("-+", "-")
      .trim
  }
  
  def createPost(userId: Long, postCreate: PostCreate): IO[Post] = IO {
    val now = Instant.now()
    val slug = generateSlug(postCreate.title)
    val excerpt = postCreate.excerpt.getOrElse(
      postCreate.content.take(200) + (if (postCreate.content.length > 200) "..." else "")
    )
    
    Post(
      id = 0L,
      authorId = userId,
      title = postCreate.title,
      slug = slug,
      content = postCreate.content,
      excerpt = excerpt,
      published = postCreate.published,
      createdAt = now,
      updatedAt = now
    )
  }.flatMap { post =>
    IO.fromFuture(IO(
      db.run(
        (Schema.posts returning Schema.posts.map(_.id) into ((post, id) => post.copy(id = id))) += post
      )
    )).flatten
  }
  
  def updatePost(postId: Long, userId: Long, update: PostUpdate): IO[Option[Post]] = {
    IO.fromFuture(IO {
      val query = Schema.posts.filter(p => p.id === postId && p.authorId === userId)
      
      db.run(query.result.headOption).flatMap {
        case Some(post) =>
          val updated = post.copy(
            title = update.title.getOrElse(post.title),
            slug = update.title.map(generateSlug).getOrElse(post.slug),
            content = update.content.getOrElse(post.content),
            excerpt = update.excerpt.getOrElse(post.excerpt),
            published = update.published.getOrElse(post.published),
            updatedAt = Instant.now()
          )
          db.run(query.update(updated)).map(_ => Some(updated))
        case None => scala.concurrent.Future.successful(None)
      }
    }).flatten
  }
  
  def deletePost(postId: Long, userId: Long): IO[Boolean] = IO.fromFuture(IO {
    db.run(Schema.posts.filter(p => p.id === postId && p.authorId === userId).delete)
      .map(_ > 0)
  }).flatten
  
  def getPostById(postId: Long): IO[Option[Post]] = IO.fromFuture(IO {
    db.run(Schema.posts.filter(_.id === postId).result.headOption)
  }).flatten
  
  def getPostBySlug(slug: String): IO[Option[PostWithAuthor]] = IO.fromFuture(IO {
    val query = for {
      post <- Schema.posts.filter(_.slug === slug)
      author <- Schema.users.filter(_.id === post.authorId)
    } yield (post, author)
    
    db.run(query.result.headOption).flatMap {
      case Some((post, author)) =>
        db.run(Schema.comments.filter(_.postId === post.id).length.result).map { count =>
          Some(PostWithAuthor(post, author, count))
        }
      case None => scala.concurrent.Future.successful(None)
    }
  }).flatten
  
  def listPosts(published: Boolean = true, limit: Int = 20, offset: Int = 0): IO[Seq[PostWithAuthor]] = {
    IO.fromFuture(IO {
      val query = for {
        post <- Schema.posts.filter(_.published === published).sortBy(_.createdAt.desc).drop(offset).take(limit)
        author <- Schema.users.filter(_.id === post.authorId)
      } yield (post, author)
      
      db.run(query.result).flatMap { results =>
        scala.concurrent.Future.sequence(results.map { case (post, author) =>
          db.run(Schema.comments.filter(_.postId === post.id).length.result).map { count =>
            PostWithAuthor(post, author, count)
          }
        })
      }
    }).flatten
  }
  
  def getPostsByAuthor(authorId: Long, limit: Int = 20): IO[Seq[Post]] = IO.fromFuture(IO {
    db.run(
      Schema.posts
        .filter(_.authorId === authorId)
        .sortBy(_.createdAt.desc)
        .take(limit)
        .result
    )
  }).flatten
}

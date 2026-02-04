package models

import slick.jdbc.SQLiteProfile.api._
import java.time.Instant

class Users(tag: Tag) extends Table[User](tag, "users") {
  def id = column[Long]("id", O.PrimaryKey, O.AutoInc)
  def username = column[String]("username", O.Unique)
  def email = column[String]("email", O.Unique)
  def passwordHash = column[String]("password_hash")
  def isAdmin = column[Boolean]("is_admin")
  def createdAt = column[Instant]("created_at")
  
  def * = (id, username, email, passwordHash, isAdmin, createdAt).mapTo[User]
}

class Sessions(tag: Tag) extends Table[Session](tag, "sessions") {
  def id = column[String]("id", O.PrimaryKey)
  def userId = column[Long]("user_id")
  def createdAt = column[Instant]("created_at")
  def expiresAt = column[Instant]("expires_at")
  
  def * = (id, userId, createdAt, expiresAt).mapTo[Session]
  
  def user = foreignKey("user_fk", userId, TableQuery[Users])(_.id, onDelete = ForeignKeyAction.Cascade)
}

class Posts(tag: Tag) extends Table[Post](tag, "posts") {
  def id = column[Long]("id", O.PrimaryKey, O.AutoInc)
  def authorId = column[Long]("author_id")
  def title = column[String]("title")
  def slug = column[String]("slug", O.Unique)
  def content = column[String]("content")
  def excerpt = column[String]("excerpt")
  def published = column[Boolean]("published")
  def createdAt = column[Instant]("created_at")
  def updatedAt = column[Instant]("updated_at")
  
  def * = (id, authorId, title, slug, content, excerpt, published, createdAt, updatedAt).mapTo[Post]
  
  def author = foreignKey("author_fk", authorId, TableQuery[Users])(_.id, onDelete = ForeignKeyAction.Cascade)
}

class Comments(tag: Tag) extends Table[Comment](tag, "comments") {
  def id = column[Long]("id", O.PrimaryKey, O.AutoInc)
  def postId = column[Long]("post_id")
  def authorId = column[Long]("author_id")
  def content = column[String]("content")
  def createdAt = column[Instant]("created_at")
  
  def * = (id, postId, authorId, content, createdAt).mapTo[Comment]
  
  def post = foreignKey("post_fk", postId, TableQuery[Posts])(_.id, onDelete = ForeignKeyAction.Cascade)
  def author = foreignKey("comment_author_fk", authorId, TableQuery[Users])(_.id, onDelete = ForeignKeyAction.Cascade)
}

object Schema {
  val users = TableQuery[Users]
  val sessions = TableQuery[Sessions]
  val posts = TableQuery[Posts]
  val comments = TableQuery[Comments]
}

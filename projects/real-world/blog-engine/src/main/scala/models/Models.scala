package models

import java.time.Instant

case class User(
  id: Long,
  username: String,
  email: String,
  passwordHash: String,
  isAdmin: Boolean,
  createdAt: Instant
)

case class UserCreate(
  username: String,
  email: String,
  password: String
)

case class UserLogin(
  username: String,
  password: String
)

case class Session(
  id: String,
  userId: Long,
  createdAt: Instant,
  expiresAt: Instant
)

case class Post(
  id: Long,
  authorId: Long,
  title: String,
  slug: String,
  content: String,
  excerpt: String,
  published: Boolean,
  createdAt: Instant,
  updatedAt: Instant
)

case class PostCreate(
  title: String,
  content: String,
  excerpt: Option[String],
  published: Boolean
)

case class PostUpdate(
  title: Option[String],
  content: Option[String],
  excerpt: Option[String],
  published: Option[Boolean]
)

case class Comment(
  id: Long,
  postId: Long,
  authorId: Long,
  content: String,
  createdAt: Instant
)

case class CommentCreate(
  postId: Long,
  content: String
)

case class PostWithAuthor(
  post: Post,
  author: User,
  commentCount: Int
)

package services

import cats.effect._
import models._
import slick.jdbc.SQLiteProfile.api._
import java.time.Instant
import scala.concurrent.ExecutionContext
import java.util.UUID
import com.github.t3hnar.bcrypt._

class UserService(db: Database)(implicit ec: ExecutionContext) {
  
  def createUser(userCreate: UserCreate): IO[Either[String, User]] = IO.fromFuture(IO {
    val passwordHash = userCreate.password.bcrypt
    val user = User(
      id = 0L,
      username = userCreate.username,
      email = userCreate.email,
      passwordHash = passwordHash,
      isAdmin = false,
      createdAt = Instant.now()
    )
    
    db.run(
      (Schema.users returning Schema.users.map(_.id) into ((user, id) => user.copy(id = id))) += user
    ).map(Right(_)).recover {
      case ex: Exception => Left(s"Failed to create user: ${ex.getMessage}")
    }
  }).flatten
  
  def authenticate(login: UserLogin): IO[Option[User]] = IO.fromFuture(IO {
    db.run(Schema.users.filter(_.username === login.username).result.headOption).map {
      case Some(user) if login.password.isBcrypted(user.passwordHash) => Some(user)
      case _ => None
    }
  }).flatten
  
  def getUserById(id: Long): IO[Option[User]] = IO.fromFuture(IO {
    db.run(Schema.users.filter(_.id === id).result.headOption)
  }).flatten
  
  def getUserByUsername(username: String): IO[Option[User]] = IO.fromFuture(IO {
    db.run(Schema.users.filter(_.username === username).result.headOption)
  }).flatten
}

class SessionService(db: Database)(implicit ec: ExecutionContext) {
  private val sessionDuration = java.time.Duration.ofDays(7)
  
  def createSession(userId: Long): IO[Session] = IO {
    val session = Session(
      id = UUID.randomUUID().toString,
      userId = userId,
      createdAt = Instant.now(),
      expiresAt = Instant.now().plus(sessionDuration)
    )
    session
  }.flatMap { session =>
    IO.fromFuture(IO(db.run(Schema.sessions += session))).map(_ => session)
  }
  
  def getSession(sessionId: String): IO[Option[Session]] = IO.fromFuture(IO {
    db.run(Schema.sessions.filter(_.id === sessionId).result.headOption).map {
      case Some(session) if session.expiresAt.isAfter(Instant.now()) => Some(session)
      case _ => None
    }
  }).flatten
  
  def deleteSession(sessionId: String): IO[Unit] = IO.fromFuture(IO {
    db.run(Schema.sessions.filter(_.id === sessionId).delete).map(_ => ())
  }).flatten
  
  def cleanExpiredSessions(): IO[Int] = IO.fromFuture(IO {
    db.run(Schema.sessions.filter(_.expiresAt < Instant.now()).delete)
  }).flatten
}

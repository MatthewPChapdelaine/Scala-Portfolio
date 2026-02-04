package models

import slick.jdbc.SQLiteProfile.api._
import java.time.Instant

class Users(tag: Tag) extends Table[User](tag, "users") {
  def id = column[Long]("id", O.PrimaryKey, O.AutoInc)
  def username = column[String]("username", O.Unique)
  def online = column[Boolean]("online")
  def lastSeen = column[Instant]("last_seen")
  
  def * = (id, username, online, lastSeen).mapTo[User]
}

class Rooms(tag: Tag) extends Table[Room](tag, "rooms") {
  def id = column[Long]("id", O.PrimaryKey, O.AutoInc)
  def name = column[String]("name", O.Unique)
  def description = column[String]("description")
  def createdAt = column[Instant]("created_at")
  
  def * = (id, name, description, createdAt).mapTo[Room]
}

class Messages(tag: Tag) extends Table[Message](tag, "messages") {
  def id = column[Long]("id", O.PrimaryKey, O.AutoInc)
  def roomId = column[Long]("room_id")
  def senderId = column[Long]("sender_id")
  def recipientId = column[Option[Long]]("recipient_id")
  def content = column[String]("content")
  def timestamp = column[Instant]("timestamp")
  
  def * = (id, roomId, senderId, recipientId, content, timestamp).mapTo[Message]
  
  def room = foreignKey("room_fk", roomId, TableQuery[Rooms])(_.id, onDelete = ForeignKeyAction.Cascade)
  def sender = foreignKey("sender_fk", senderId, TableQuery[Users])(_.id, onDelete = ForeignKeyAction.Cascade)
}

object Schema {
  val users = TableQuery[Users]
  val rooms = TableQuery[Rooms]
  val messages = TableQuery[Messages]
}

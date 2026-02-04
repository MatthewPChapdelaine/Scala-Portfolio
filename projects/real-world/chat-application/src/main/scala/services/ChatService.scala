package services

import akka.actor.typed.ActorRef
import akka.stream.scaladsl.{Flow, Sink, Source}
import akka.stream.{Materializer, OverflowStrategy}
import akka.actor.typed.scaladsl.AskPattern._
import akka.util.Timeout
import scala.concurrent.{ExecutionContext, Future}
import scala.concurrent.duration._
import actors._
import models._
import io.circe.syntax._
import io.circe.parser._
import io.circe.generic.auto._

class ChatService(
  roomManager: ActorRef[RoomManager.Command],
  messageRepository: MessageRepository
)(implicit ec: ExecutionContext, timeout: Timeout, mat: Materializer) {
  
  def createWebSocketFlow(username: String): Flow[String, String, Any] = {
    val (actorRef, source) = Source
      .actorRef[String](
        completionMatcher = PartialFunction.empty,
        failureMatcher = PartialFunction.empty,
        bufferSize = 100,
        overflowStrategy = OverflowStrategy.dropHead
      )
      .preMaterialize()
    
    var currentRoomId: Option[Long] = None
    var currentUsername = username
    
    val sink = Sink.foreach[String] { msgStr =>
      decode[Map[String, String]](msgStr) match {
        case Right(json) =>
          json.get("type") match {
            case Some("join") =>
              json.get("roomId").flatMap(_.toLongOption).foreach { roomId =>
                currentRoomId = Some(roomId)
                // Join room logic would go here
                actorRef ! s"""{"type":"joined","roomId":$roomId}"""
              }
            
            case Some("message") =>
              (currentRoomId, json.get("content")) match {
                case (Some(roomId), Some(content)) =>
                  roomManager ! RoomManager.SendMessage(roomId, currentUsername, content)
                  messageRepository.saveMessage(roomId, 0, None, content)
                case _ =>
              }
            
            case Some("private") =>
              (json.get("recipient"), json.get("content")) match {
                case (Some(recipient), Some(content)) =>
                  actorRef ! s"""{"type":"private","from":"$currentUsername","content":"$content"}"""
                case _ =>
              }
            
            case Some("listRooms") =>
              // List rooms logic
              actorRef ! s"""{"type":"rooms","rooms":[]}"""
            
            case _ =>
              actorRef ! s"""{"type":"error","message":"Unknown message type"}"""
          }
        case Left(err) =>
          actorRef ! s"""{"type":"error","message":"Invalid JSON: ${err.getMessage}"}"""
      }
    }
    
    Flow.fromSinkAndSource(sink, source)
  }
  
  def listRooms(): Future[List[RoomInfo]] = {
    roomManager.ask[models.RoomList](ref => RoomManager.ListRooms(ref)).map(_.rooms)
  }
  
  def createRoom(name: String, description: String): Future[Long] = {
    roomManager.ask[RoomManager.RoomCreated](ref => 
      RoomManager.CreateRoom(name, description, ref)
    ).map(_.roomId)
  }
  
  def getRoomHistory(roomId: Long, limit: Int = 50): Future[Seq[Message]] = {
    messageRepository.getRecentMessages(roomId, limit)
  }
}

class MessageRepository(db: slick.jdbc.SQLiteProfile.backend.Database)(implicit ec: ExecutionContext) {
  import slick.jdbc.SQLiteProfile.api._
  
  def saveMessage(roomId: Long, senderId: Long, recipientId: Option[Long], content: String): Future[Long] = {
    val message = Message(0, roomId, senderId, recipientId, content, java.time.Instant.now())
    db.run(
      (Schema.messages returning Schema.messages.map(_.id)) += message
    )
  }
  
  def getRecentMessages(roomId: Long, limit: Int): Future[Seq[Message]] = {
    db.run(
      Schema.messages
        .filter(_.roomId === roomId)
        .sortBy(_.timestamp.desc)
        .take(limit)
        .result
    )
  }
  
  def getPrivateMessages(userId1: Long, userId2: Long, limit: Int): Future[Seq[Message]] = {
    db.run(
      Schema.messages
        .filter(m => 
          (m.senderId === userId1 && m.recipientId === userId2) ||
          (m.senderId === userId2 && m.recipientId === userId1)
        )
        .sortBy(_.timestamp.desc)
        .take(limit)
        .result
    )
  }
}

class UserRepository(db: slick.jdbc.SQLiteProfile.backend.Database)(implicit ec: ExecutionContext) {
  import slick.jdbc.SQLiteProfile.api._
  
  def createUser(username: String): Future[User] = {
    val user = User(0, username, online = true, java.time.Instant.now())
    db.run(
      (Schema.users returning Schema.users.map(_.id) into ((user, id) => user.copy(id = id))) += user
    )
  }
  
  def getUser(username: String): Future[Option[User]] = {
    db.run(Schema.users.filter(_.username === username).result.headOption)
  }
  
  def setUserOnline(userId: Long, online: Boolean): Future[Int] = {
    db.run(
      Schema.users
        .filter(_.id === userId)
        .map(u => (u.online, u.lastSeen))
        .update((online, java.time.Instant.now()))
    )
  }
  
  def getOnlineUsers(): Future[Seq[User]] = {
    db.run(Schema.users.filter(_.online === true).result)
  }
}

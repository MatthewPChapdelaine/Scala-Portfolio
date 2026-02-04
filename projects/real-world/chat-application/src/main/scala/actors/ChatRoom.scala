package actors

import akka.actor.typed.{ActorRef, Behavior}
import akka.actor.typed.scaladsl.{ActorContext, Behaviors}
import models._

object ChatRoom {
  
  sealed trait Command
  case class Join(username: String, replyTo: ActorRef[SessionEvent]) extends Command
  case class Leave(username: String) extends Command
  case class PostMessage(username: String, content: String) extends Command
  case class GetUsers(replyTo: ActorRef[UserList]) extends Command
  
  sealed trait SessionEvent
  case class SessionGranted(handle: ActorRef[PostMessage]) extends SessionEvent
  case class SessionDenied(reason: String) extends SessionEvent
  case class MessagePosted(username: String, content: String, timestamp: Long) extends SessionEvent
  case class UserJoinedRoom(username: String) extends SessionEvent
  case class UserLeftRoom(username: String) extends SessionEvent
  
  private case class UserSession(username: String, actor: ActorRef[SessionEvent])
  
  def apply(roomId: Long, roomName: String): Behavior[Command] = {
    chatRoom(roomId, roomName, Map.empty)
  }
  
  private def chatRoom(
    roomId: Long,
    roomName: String,
    sessions: Map[String, UserSession]
  ): Behavior[Command] = {
    Behaviors.receive { (context, message) =>
      message match {
        case Join(username, replyTo) =>
          if (sessions.contains(username)) {
            replyTo ! SessionDenied(s"Username '$username' is already taken")
            Behaviors.same
          } else {
            val session = UserSession(username, replyTo)
            replyTo ! SessionGranted(context.self.narrow[PostMessage])
            
            // Notify all users about the new joiner
            sessions.values.foreach(_.actor ! UserJoinedRoom(username))
            
            context.log.info(s"User $username joined room $roomName")
            chatRoom(roomId, roomName, sessions + (username -> session))
          }
        
        case Leave(username) =>
          sessions.get(username).foreach { _ =>
            // Notify all remaining users
            sessions.values.foreach(_.actor ! UserLeftRoom(username))
            context.log.info(s"User $username left room $roomName")
          }
          chatRoom(roomId, roomName, sessions - username)
        
        case PostMessage(username, content) =>
          val timestamp = System.currentTimeMillis()
          val notification = MessagePosted(username, content, timestamp)
          
          // Broadcast to all users in the room
          sessions.values.foreach(_.actor ! notification)
          
          Behaviors.same
        
        case GetUsers(replyTo) =>
          replyTo ! UserList(sessions.keys.toList)
          Behaviors.same
      }
    }
  }
}

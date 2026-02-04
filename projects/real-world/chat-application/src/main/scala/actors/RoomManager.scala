package actors

import akka.actor.typed.{ActorRef, Behavior}
import akka.actor.typed.scaladsl.Behaviors
import models._
import scala.collection.mutable

object RoomManager {
  
  sealed trait Command
  case class GetRoom(roomId: Long, replyTo: ActorRef[RoomResponse]) extends Command
  case class CreateRoom(name: String, description: String, replyTo: ActorRef[RoomCreated]) extends Command
  case class ListRooms(replyTo: ActorRef[RoomList]) extends Command
  case class JoinRoom(roomId: Long, username: String, replyTo: ActorRef[ChatRoom.SessionEvent]) extends Command
  case class LeaveRoom(roomId: Long, username: String) extends Command
  case class SendMessage(roomId: Long, username: String, content: String) extends Command
  case class GetRoomUsers(roomId: Long, replyTo: ActorRef[UserList]) extends Command
  
  sealed trait Response
  case class RoomResponse(room: Option[ActorRef[ChatRoom.Command]]) extends Response
  case class RoomCreated(roomId: Long, room: ActorRef[ChatRoom.Command]) extends Response
  
  private case class RoomState(
    room: Room,
    actor: ActorRef[ChatRoom.Command],
    userCount: Int
  )
  
  def apply(): Behavior[Command] = {
    Behaviors.setup { context =>
      val rooms = mutable.Map.empty[Long, RoomState]
      var nextRoomId = 1L
      
      // Create default rooms
      val defaultRooms = List(
        ("General", "General discussion"),
        ("Random", "Off-topic chat"),
        ("Tech", "Technology discussion")
      )
      
      defaultRooms.foreach { case (name, description) =>
        val roomActor = context.spawn(ChatRoom(nextRoomId, name), s"room-$nextRoomId")
        val room = Room(nextRoomId, name, description, java.time.Instant.now())
        rooms += (nextRoomId -> RoomState(room, roomActor, 0))
        context.log.info(s"Created default room: $name (ID: $nextRoomId)")
        nextRoomId += 1
      }
      
      roomManager(rooms, nextRoomId)
    }
  }
  
  private def roomManager(
    rooms: mutable.Map[Long, RoomState],
    nextRoomId: Long
  ): Behavior[Command] = {
    Behaviors.receive { (context, message) =>
      message match {
        case GetRoom(roomId, replyTo) =>
          replyTo ! RoomResponse(rooms.get(roomId).map(_.actor))
          Behaviors.same
        
        case CreateRoom(name, description, replyTo) =>
          val roomActor = context.spawn(ChatRoom(nextRoomId, name), s"room-$nextRoomId")
          val room = Room(nextRoomId, name, description, java.time.Instant.now())
          rooms += (nextRoomId -> RoomState(room, roomActor, 0))
          context.log.info(s"Created room: $name (ID: $nextRoomId)")
          replyTo ! RoomCreated(nextRoomId, roomActor)
          roomManager(rooms, nextRoomId + 1)
        
        case ListRooms(replyTo) =>
          val roomList = rooms.values.map { state =>
            RoomInfo(state.room.id, state.room.name, state.room.description, state.userCount)
          }.toList
          replyTo ! models.RoomList(roomList)
          Behaviors.same
        
        case JoinRoom(roomId, username, replyTo) =>
          rooms.get(roomId) match {
            case Some(state) =>
              state.actor ! ChatRoom.Join(username, replyTo)
              rooms(roomId) = state.copy(userCount = state.userCount + 1)
            case None =>
              replyTo ! ChatRoom.SessionDenied(s"Room $roomId not found")
          }
          Behaviors.same
        
        case LeaveRoom(roomId, username) =>
          rooms.get(roomId).foreach { state =>
            state.actor ! ChatRoom.Leave(username)
            val newCount = Math.max(0, state.userCount - 1)
            rooms(roomId) = state.copy(userCount = newCount)
          }
          Behaviors.same
        
        case SendMessage(roomId, username, content) =>
          rooms.get(roomId).foreach { state =>
            state.actor ! ChatRoom.PostMessage(username, content)
          }
          Behaviors.same
        
        case GetRoomUsers(roomId, replyTo) =>
          rooms.get(roomId).foreach { state =>
            state.actor ! ChatRoom.GetUsers(replyTo)
          }
          Behaviors.same
      }
    }
  }
}

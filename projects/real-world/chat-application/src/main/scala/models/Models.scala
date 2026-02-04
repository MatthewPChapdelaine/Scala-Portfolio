package models

import java.time.Instant

case class User(
  id: Long,
  username: String,
  online: Boolean,
  lastSeen: Instant
)

case class Room(
  id: Long,
  name: String,
  description: String,
  createdAt: Instant
)

case class Message(
  id: Long,
  roomId: Long,
  senderId: Long,
  recipientId: Option[Long], // None for room messages, Some for private messages
  content: String,
  timestamp: Instant
)

// WebSocket protocol messages
sealed trait WsMessage

case class JoinRoom(roomId: Long, username: String) extends WsMessage
case class LeaveRoom(roomId: Long) extends WsMessage
case class SendMessage(roomId: Long, content: String) extends WsMessage
case class PrivateMessage(recipientUsername: String, content: String) extends WsMessage
case class ListUsers(roomId: Long) extends WsMessage
case class ListRooms() extends WsMessage

// Server to client messages
case class UserJoined(username: String, roomId: Long) extends WsMessage
case class UserLeft(username: String, roomId: Long) extends WsMessage
case class ChatMessage(username: String, content: String, timestamp: Long, isPrivate: Boolean = false) extends WsMessage
case class UserList(users: List[String]) extends WsMessage
case class RoomList(rooms: List[RoomInfo]) extends WsMessage
case class ErrorMessage(error: String) extends WsMessage
case class SystemMessage(message: String) extends WsMessage

case class RoomInfo(id: Long, name: String, description: String, userCount: Int)

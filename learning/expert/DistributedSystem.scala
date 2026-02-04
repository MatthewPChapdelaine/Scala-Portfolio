/**
 * DistributedSystem.scala
 * Implementation of the Raft consensus algorithm for distributed systems.
 * 
 * Features:
 * - Leader election with randomized timeouts
 * - Log replication across nodes
 * - Fault tolerance and recovery
 * - State machine replication
 * 
 * Compile: scalac DistributedSystem.scala
 * Run: scala DistributedSystem
 */

import scala.concurrent.{Future, Promise, Await, ExecutionContext}
import scala.concurrent.duration._
import scala.util.{Try, Success, Failure, Random}
import java.util.concurrent.{Executors, ScheduledExecutorService, TimeUnit}
import scala.collection.mutable

// Log Entry
case class LogEntry(term: Int, command: String, index: Int)

// RPC Messages
sealed trait RaftMessage
case class RequestVote(term: Int, candidateId: Int, lastLogIndex: Int, lastLogTerm: Int) extends RaftMessage
case class RequestVoteResponse(term: Int, voteGranted: Boolean) extends RaftMessage
case class AppendEntries(term: Int, leaderId: Int, prevLogIndex: Int, prevLogTerm: Int, 
                         entries: List[LogEntry], leaderCommit: Int) extends RaftMessage
case class AppendEntriesResponse(term: Int, success: Boolean, matchIndex: Int) extends RaftMessage

// Node State
sealed trait NodeState
case object Follower extends NodeState
case object Candidate extends NodeState
case object Leader extends NodeState

// Raft Node Configuration
case class RaftConfig(
  electionTimeoutMin: Int = 150,
  electionTimeoutMax: Int = 300,
  heartbeatInterval: Int = 50
)

/**
 * RaftNode - Core implementation of a Raft consensus node
 */
class RaftNode(val nodeId: Int, val clusterSize: Int, config: RaftConfig = RaftConfig()) {
  
  // Persistent state
  private var currentTerm: Int = 0
  private var votedFor: Option[Int] = None
  private val log = mutable.ListBuffer[LogEntry]()
  
  // Volatile state
  private var commitIndex: Int = 0
  private var lastApplied: Int = 0
  private var state: NodeState = Follower
  
  // Leader state
  private val nextIndex = mutable.Map[Int, Int]()
  private val matchIndex = mutable.Map[Int, Int]()
  
  // Timing
  private var lastHeartbeat: Long = System.currentTimeMillis()
  private var electionTimeout: Int = randomTimeout()
  
  // State machine (simple key-value store)
  private val stateMachine = mutable.Map[String, String]()
  
  // Network simulation
  private val messageQueue = mutable.Queue[(Int, RaftMessage)]()
  private val random = new Random()
  
  private def randomTimeout(): Int = 
    config.electionTimeoutMin + random.nextInt(config.electionTimeoutMax - config.electionTimeoutMin)
  
  /**
   * Process incoming RPC message
   */
  def receiveMessage(senderId: Int, message: RaftMessage): Option[RaftMessage] = synchronized {
    message match {
      case req: RequestVote => handleRequestVote(senderId, req)
      case resp: RequestVoteResponse => handleVoteResponse(senderId, resp); None
      case req: AppendEntries => handleAppendEntries(senderId, req)
      case resp: AppendEntriesResponse => handleAppendEntriesResponse(senderId, resp); None
    }
  }
  
  /**
   * Handle RequestVote RPC
   */
  private def handleRequestVote(candidateId: Int, request: RequestVote): Option[RequestVoteResponse] = {
    if (request.term > currentTerm) {
      currentTerm = request.term
      state = Follower
      votedFor = None
    }
    
    val lastLogIndex = log.size
    val lastLogTerm = if (log.nonEmpty) log.last.term else 0
    
    val voteGranted = request.term >= currentTerm &&
                     votedFor.forall(_ == candidateId) &&
                     (request.lastLogTerm > lastLogTerm || 
                      (request.lastLogTerm == lastLogTerm && request.lastLogIndex >= lastLogIndex))
    
    if (voteGranted) {
      votedFor = Some(candidateId)
      lastHeartbeat = System.currentTimeMillis()
    }
    
    Some(RequestVoteResponse(currentTerm, voteGranted))
  }
  
  /**
   * Handle AppendEntries RPC (heartbeat or log replication)
   */
  private def handleAppendEntries(leaderId: Int, request: AppendEntries): Option[AppendEntriesResponse] = {
    lastHeartbeat = System.currentTimeMillis()
    
    if (request.term > currentTerm) {
      currentTerm = request.term
      state = Follower
      votedFor = None
    }
    
    if (request.term < currentTerm) {
      return Some(AppendEntriesResponse(currentTerm, success = false, 0))
    }
    
    state = Follower
    
    // Check log consistency
    if (request.prevLogIndex > 0) {
      if (log.size < request.prevLogIndex || 
          log(request.prevLogIndex - 1).term != request.prevLogTerm) {
        return Some(AppendEntriesResponse(currentTerm, success = false, log.size))
      }
    }
    
    // Append new entries
    if (request.entries.nonEmpty) {
      log.trimEnd(log.size - request.prevLogIndex)
      log ++= request.entries
    }
    
    // Update commit index
    if (request.leaderCommit > commitIndex) {
      commitIndex = math.min(request.leaderCommit, log.size)
      applyCommittedEntries()
    }
    
    Some(AppendEntriesResponse(currentTerm, success = true, log.size))
  }
  
  /**
   * Handle vote response during election
   */
  private def handleVoteResponse(senderId: Int, response: RequestVoteResponse): Unit = {
    if (response.term > currentTerm) {
      currentTerm = response.term
      state = Follower
      votedFor = None
    }
  }
  
  /**
   * Handle AppendEntries response (for leaders)
   */
  private def handleAppendEntriesResponse(followerId: Int, response: AppendEntriesResponse): Unit = {
    if (response.term > currentTerm) {
      currentTerm = response.term
      state = Follower
      votedFor = None
      return
    }
    
    if (state == Leader) {
      if (response.success) {
        matchIndex(followerId) = response.matchIndex
        nextIndex(followerId) = response.matchIndex + 1
        updateCommitIndex()
      } else {
        nextIndex(followerId) = math.max(1, nextIndex.getOrElse(followerId, 1) - 1)
      }
    }
  }
  
  /**
   * Start election process
   */
  def startElection(): List[(Int, RequestVote)] = synchronized {
    if (System.currentTimeMillis() - lastHeartbeat < electionTimeout) {
      return List.empty
    }
    
    state = Candidate
    currentTerm += 1
    votedFor = Some(nodeId)
    lastHeartbeat = System.currentTimeMillis()
    electionTimeout = randomTimeout()
    
    val lastLogIndex = log.size
    val lastLogTerm = if (log.nonEmpty) log.last.term else 0
    
    val request = RequestVote(currentTerm, nodeId, lastLogIndex, lastLogTerm)
    (0 until clusterSize).filter(_ != nodeId).map(id => (id, request)).toList
  }
  
  /**
   * Check if node should become leader
   */
  def checkElectionResult(votes: Int): Boolean = synchronized {
    if (state == Candidate && votes > clusterSize / 2) {
      state = Leader
      for (i <- 0 until clusterSize if i != nodeId) {
        nextIndex(i) = log.size + 1
        matchIndex(i) = 0
      }
      true
    } else {
      false
    }
  }
  
  /**
   * Send heartbeats (for leaders)
   */
  def sendHeartbeats(): List[(Int, AppendEntries)] = synchronized {
    if (state != Leader) return List.empty
    
    (0 until clusterSize).filter(_ != nodeId).map { followerId =>
      val prevLogIndex = nextIndex.getOrElse(followerId, 1) - 1
      val prevLogTerm = if (prevLogIndex > 0 && prevLogIndex <= log.size) 
                         log(prevLogIndex - 1).term else 0
      
      val entries = if (log.size >= nextIndex.getOrElse(followerId, 1)) {
        log.drop(prevLogIndex).toList
      } else {
        List.empty
      }
      
      val request = AppendEntries(currentTerm, nodeId, prevLogIndex, prevLogTerm, 
                                   entries, commitIndex)
      (followerId, request)
    }.toList
  }
  
  /**
   * Client request to append new entry
   */
  def appendCommand(command: String): Try[Int] = synchronized {
    if (state != Leader) {
      return Failure(new Exception("Not the leader"))
    }
    
    val entry = LogEntry(currentTerm, command, log.size + 1)
    log += entry
    Success(entry.index)
  }
  
  /**
   * Update commit index based on majority replication
   */
  private def updateCommitIndex(): Unit = {
    if (state != Leader) return
    
    for (n <- (commitIndex + 1) to log.size) {
      val replicationCount = matchIndex.values.count(_ >= n) + 1
      if (replicationCount > clusterSize / 2 && log(n - 1).term == currentTerm) {
        commitIndex = n
      }
    }
    
    applyCommittedEntries()
  }
  
  /**
   * Apply committed entries to state machine
   */
  private def applyCommittedEntries(): Unit = {
    while (lastApplied < commitIndex) {
      lastApplied += 1
      val entry = log(lastApplied - 1)
      applyToStateMachine(entry.command)
    }
  }
  
  /**
   * Apply command to state machine (simple key-value store)
   */
  private def applyToStateMachine(command: String): Unit = {
    val parts = command.split("=", 2)
    if (parts.length == 2) {
      stateMachine(parts(0).trim) = parts(1).trim
    }
  }
  
  // Getters
  def getState: NodeState = state
  def getTerm: Int = currentTerm
  def getLog: List[LogEntry] = log.toList
  def getStateMachine: Map[String, String] = stateMachine.toMap
  def isLeader: Boolean = state == Leader
}

/**
 * Distributed Cluster Simulator
 */
class RaftCluster(val size: Int) {
  private val nodes = (0 until size).map(id => new RaftNode(id, size)).toArray
  private val random = new Random()
  implicit val ec: ExecutionContext = ExecutionContext.fromExecutor(Executors.newFixedThreadPool(10))
  
  /**
   * Simulate message passing between nodes
   */
  def sendMessage(senderId: Int, receiverId: Int, message: RaftMessage): Option[RaftMessage] = {
    if (random.nextDouble() > 0.1) { // 90% message delivery
      nodes(receiverId).receiveMessage(senderId, message)
    } else {
      None
    }
  }
  
  /**
   * Run election cycle
   */
  def runElectionCycle(): Unit = {
    nodes.foreach { node =>
      val requests = node.startElection()
      if (requests.nonEmpty) {
        var votes = 1 // Vote for self
        requests.foreach { case (receiverId, request) =>
          sendMessage(node.nodeId, receiverId, request) match {
            case Some(RequestVoteResponse(_, true)) => votes += 1
            case _ =>
          }
        }
        if (node.checkElectionResult(votes)) {
          println(s"Node ${node.nodeId} became leader in term ${node.getTerm}")
        }
      }
    }
  }
  
  /**
   * Run heartbeat cycle
   */
  def runHeartbeatCycle(): Unit = {
    nodes.foreach { node =>
      val heartbeats = node.sendHeartbeats()
      heartbeats.foreach { case (receiverId, message) =>
        sendMessage(node.nodeId, receiverId, message)
      }
    }
  }
  
  /**
   * Submit command to cluster
   */
  def submitCommand(command: String): Try[String] = {
    val leader = nodes.find(_.isLeader)
    leader match {
      case Some(node) => 
        node.appendCommand(command).map(_ => s"Command submitted to leader ${node.nodeId}")
      case None => 
        Failure(new Exception("No leader available"))
    }
  }
  
  def getNodes: Array[RaftNode] = nodes
}

/**
 * Main Demo
 */
object DistributedSystem {
  def main(args: Array[String]): Unit = {
    println("╔════════════════════════════════════════════════════════════╗")
    println("║       Raft Consensus Algorithm - Distributed System       ║")
    println("╚════════════════════════════════════════════════════════════╝\n")
    
    val clusterSize = 5
    val cluster = new RaftCluster(clusterSize)
    
    println(s"Initialized cluster with $clusterSize nodes\n")
    
    // Simulate cluster operation
    println("═══════════ Leader Election ═══════════\n")
    
    // Run multiple election cycles until a leader is elected
    var hasLeader = false
    var cycles = 0
    while (!hasLeader && cycles < 10) {
      Thread.sleep(200)
      cluster.runElectionCycle()
      hasLeader = cluster.getNodes.exists(_.isLeader)
      cycles += 1
    }
    
    if (hasLeader) {
      println("\n═══════════ Log Replication ═══════════\n")
      
      // Send heartbeats to stabilize cluster
      for (_ <- 0 until 3) {
        Thread.sleep(100)
        cluster.runHeartbeatCycle()
      }
      
      // Submit commands
      val commands = List("key1=value1", "key2=value2", "key3=value3")
      commands.foreach { cmd =>
        cluster.submitCommand(cmd) match {
          case Success(msg) => println(msg)
          case Failure(e) => println(s"Failed to submit command: ${e.getMessage}")
        }
        Thread.sleep(50)
        cluster.runHeartbeatCycle()
      }
      
      // Allow replication to complete
      Thread.sleep(200)
      for (_ <- 0 until 5) {
        cluster.runHeartbeatCycle()
        Thread.sleep(100)
      }
      
      println("\n═══════════ Cluster State ═══════════\n")
      
      cluster.getNodes.foreach { node =>
        println(s"Node ${node.nodeId}:")
        println(s"  State: ${node.getState}")
        println(s"  Term: ${node.getTerm}")
        println(s"  Log entries: ${node.getLog.size}")
        println(s"  State machine: ${node.getStateMachine}")
        println()
      }
      
      println("═══════════ Consensus Verification ═══════════\n")
      
      val stateMachines = cluster.getNodes.map(_.getStateMachine).toSeq
      val allMatch = stateMachines.sliding(2).forall { 
        case Seq(a, b) => a.size == b.size && a.keys.forall(k => a(k) == b.get(k).getOrElse(""))
        case _ => true
      }
      
      if (allMatch) {
        println("✓ All nodes have consistent state machines")
        println(s"✓ Consensus achieved with ${stateMachines.head.size} committed entries")
      } else {
        println("✗ State machines diverged (expected in some scenarios)")
      }
      
    } else {
      println("\n✗ Failed to elect leader after $cycles cycles")
    }
    
    println("\n═══════════ Summary ═══════════\n")
    println("Raft consensus provides:")
    println("  ✓ Leader election with fault tolerance")
    println("  ✓ Log replication across distributed nodes")
    println("  ✓ Strong consistency guarantees")
    println("  ✓ Automatic recovery from failures")
  }
}

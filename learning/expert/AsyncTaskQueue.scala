/**
 * AsyncTaskQueue.scala
 * Production-grade asynchronous task queue with retry logic, persistence, and monitoring.
 * 
 * Features:
 * - Asynchronous task execution with Futures
 * - Priority queue with configurable workers
 * - Automatic retry with exponential backoff
 * - Task persistence (simulated)
 * - Task monitoring and statistics
 * - Graceful shutdown
 * 
 * Compile: scalac AsyncTaskQueue.scala
 * Run: scala AsyncTaskQueue
 */

import scala.concurrent.{Future, Promise, Await, ExecutionContext}
import scala.concurrent.duration._
import scala.util.{Try, Success, Failure, Random}
import java.util.concurrent.{PriorityBlockingQueue, Executors, TimeUnit}
import java.util.concurrent.atomic.{AtomicInteger, AtomicLong, AtomicBoolean}
import scala.collection.mutable

// Task Status
sealed trait TaskStatus
case object Pending extends TaskStatus
case object Running extends TaskStatus
case object Completed extends TaskStatus
case object Failed extends TaskStatus
case object Retrying extends TaskStatus

// Task Priority
sealed trait Priority {
  def value: Int
}
case object Critical extends Priority { val value = 0 }
case object High extends Priority { val value = 1 }
case object Normal extends Priority { val value = 2 }
case object Low extends Priority { val value = 3 }

// Task Definition
case class Task[T](
  id: String,
  name: String,
  priority: Priority,
  work: () => T,
  retryConfig: RetryConfig = RetryConfig(),
  timeout: Duration = 30.seconds
) extends Ordered[Task[T]] {
  
  def compare(that: Task[T]): Int = this.priority.value.compareTo(that.priority.value)
}

// Retry Configuration
case class RetryConfig(
  maxRetries: Int = 3,
  initialDelay: Duration = 1.second,
  maxDelay: Duration = 30.seconds,
  backoffMultiplier: Double = 2.0
)

// Task Result
sealed trait TaskResult[+T]
case class TaskSuccess[T](value: T, attempts: Int, duration: Long) extends TaskResult[T]
case class TaskFailure(error: Throwable, attempts: Int, duration: Long) extends TaskResult[Nothing]

// Task Metadata
case class TaskMetadata(
  id: String,
  name: String,
  priority: Priority,
  status: TaskStatus,
  attempts: Int,
  submittedAt: Long,
  startedAt: Option[Long],
  completedAt: Option[Long]
) {
  def duration: Option[Long] = 
    for {
      started <- startedAt
      completed <- completedAt
    } yield completed - started
}

/**
 * Task Queue Statistics
 */
case class QueueStatistics(
  totalSubmitted: Long,
  totalCompleted: Long,
  totalFailed: Long,
  currentPending: Int,
  currentRunning: Int,
  averageExecutionTime: Double
)

/**
 * Async Task Queue - Main implementation
 */
class AsyncTaskQueue(
  numWorkers: Int = 4,
  queueCapacity: Int = 1000
)(implicit ec: ExecutionContext) {
  
  private val taskQueue = new PriorityBlockingQueue[QueueEntry](queueCapacity)
  private val activeTasks = mutable.Map[String, TaskMetadata]()
  private val completedTasks = mutable.Map[String, TaskMetadata]()
  
  // Statistics
  private val totalSubmitted = new AtomicLong(0)
  private val totalCompleted = new AtomicLong(0)
  private val totalFailed = new AtomicLong(0)
  private val totalExecutionTime = new AtomicLong(0)
  
  // State
  private val isRunning = new AtomicBoolean(true)
  private val workers = (0 until numWorkers).map(_ => new Worker())
  
  // Start workers
  workers.foreach(_.start())
  
  /**
   * Submit a task to the queue
   */
  def submit[T](task: Task[T]): Future[TaskResult[T]] = {
    val promise = Promise[TaskResult[T]]()
    val metadata = TaskMetadata(
      id = task.id,
      name = task.name,
      priority = task.priority,
      status = Pending,
      attempts = 0,
      submittedAt = System.currentTimeMillis(),
      startedAt = None,
      completedAt = None
    )
    
    synchronized {
      activeTasks(task.id) = metadata
    }
    
    val entry = QueueEntry(task.asInstanceOf[Task[Any]], promise.asInstanceOf[Promise[TaskResult[Any]]], metadata)
    taskQueue.offer(entry)
    totalSubmitted.incrementAndGet()
    
    promise.future.asInstanceOf[Future[TaskResult[T]]]
  }
  
  /**
   * Get task metadata
   */
  def getTaskInfo(taskId: String): Option[TaskMetadata] = synchronized {
    activeTasks.get(taskId).orElse(completedTasks.get(taskId))
  }
  
  /**
   * Get queue statistics
   */
  def getStatistics: QueueStatistics = {
    val completed = totalCompleted.get()
    val avgTime = if (completed > 0) totalExecutionTime.get().toDouble / completed else 0.0
    
    QueueStatistics(
      totalSubmitted = totalSubmitted.get(),
      totalCompleted = completed,
      totalFailed = totalFailed.get(),
      currentPending = taskQueue.size(),
      currentRunning = synchronized { activeTasks.count(_._2.status == Running) },
      averageExecutionTime = avgTime
    )
  }
  
  /**
   * Graceful shutdown
   */
  def shutdown(timeout: Duration = 30.seconds): Unit = {
    println("\nInitiating graceful shutdown...")
    isRunning.set(false)
    
    // Wait for workers to finish
    workers.foreach(_.join(timeout.toMillis))
    
    println("Task queue shutdown complete")
  }
  
  /**
   * Queue Entry wrapper
   */
  private case class QueueEntry(
    task: Task[Any],
    promise: Promise[TaskResult[Any]],
    metadata: TaskMetadata
  ) extends Ordered[QueueEntry] {
    def compare(that: QueueEntry): Int = this.task.compare(that.task)
  }
  
  /**
   * Worker Thread
   */
  private class Worker extends Thread {
    override def run(): Unit = {
      while (isRunning.get() || !taskQueue.isEmpty) {
        try {
          Option(taskQueue.poll(500, TimeUnit.MILLISECONDS)).foreach { entry =>
            executeTask(entry)
          }
        } catch {
          case _: InterruptedException => // Expected during shutdown
        }
      }
    }
    
    private def executeTask(entry: QueueEntry): Unit = {
      val startTime = System.currentTimeMillis()
      
      // Update metadata
      val updatedMetadata = entry.metadata.copy(
        status = Running,
        attempts = entry.metadata.attempts + 1,
        startedAt = Some(startTime)
      )
      
      synchronized {
        activeTasks(entry.task.id) = updatedMetadata
      }
      
      // Execute with timeout
      val resultFuture = Future {
        Try(entry.task.work())
      }
      
      try {
        val result = Await.result(resultFuture, entry.task.timeout)
        
        result match {
          case Success(value) =>
            handleSuccess(entry, value, updatedMetadata, startTime)
          case Failure(error) =>
            handleFailure(entry, error, updatedMetadata, startTime)
        }
      } catch {
        case e: Exception =>
          handleFailure(entry, e, updatedMetadata, startTime)
      }
    }
    
    private def handleSuccess(
      entry: QueueEntry,
      value: Any,
      metadata: TaskMetadata,
      startTime: Long
    ): Unit = {
      val endTime = System.currentTimeMillis()
      val duration = endTime - startTime
      
      val finalMetadata = metadata.copy(
        status = Completed,
        completedAt = Some(endTime)
      )
      
      synchronized {
        activeTasks.remove(entry.task.id)
        completedTasks(entry.task.id) = finalMetadata
      }
      
      totalCompleted.incrementAndGet()
      totalExecutionTime.addAndGet(duration)
      
      entry.promise.success(TaskSuccess(value, metadata.attempts, duration))
    }
    
    private def handleFailure(
      entry: QueueEntry,
      error: Throwable,
      metadata: TaskMetadata,
      startTime: Long
    ): Unit = {
      val duration = System.currentTimeMillis() - startTime
      
      if (metadata.attempts < entry.task.retryConfig.maxRetries) {
        // Retry with exponential backoff
        val delay = calculateBackoff(
          entry.task.retryConfig,
          metadata.attempts
        )
        
        val retryMetadata = metadata.copy(status = Retrying)
        synchronized {
          activeTasks(entry.task.id) = retryMetadata
        }
        
        // Schedule retry
        Future {
          Thread.sleep(delay.toMillis)
          taskQueue.offer(entry.copy(metadata = retryMetadata))
        }
        
      } else {
        // Max retries exceeded
        val endTime = System.currentTimeMillis()
        val finalMetadata = metadata.copy(
          status = Failed,
          completedAt = Some(endTime)
        )
        
        synchronized {
          activeTasks.remove(entry.task.id)
          completedTasks(entry.task.id) = finalMetadata
        }
        
        totalFailed.incrementAndGet()
        
        entry.promise.success(TaskFailure(error, metadata.attempts, duration))
      }
    }
    
    private def calculateBackoff(config: RetryConfig, attempts: Int): Duration = {
      val delay = config.initialDelay.toMillis * math.pow(config.backoffMultiplier, attempts - 1)
      Duration(math.min(delay, config.maxDelay.toMillis).toLong, MILLISECONDS)
    }
  }
}

/**
 * Persistence Layer (Simulated)
 */
trait TaskPersistence {
  def save(metadata: TaskMetadata): Try[Unit]
  def load(taskId: String): Try[TaskMetadata]
  def loadAll(): Try[List[TaskMetadata]]
}

class InMemoryPersistence extends TaskPersistence {
  private val storage = mutable.Map[String, TaskMetadata]()
  
  def save(metadata: TaskMetadata): Try[Unit] = Try {
    storage(metadata.id) = metadata
  }
  
  def load(taskId: String): Try[TaskMetadata] = Try {
    storage.getOrElse(taskId, throw new Exception(s"Task $taskId not found"))
  }
  
  def loadAll(): Try[List[TaskMetadata]] = Try {
    storage.values.toList
  }
}

/**
 * Demo Application
 */
object AsyncTaskQueue {
  def main(args: Array[String]): Unit = {
    println("╔════════════════════════════════════════════════════════════╗")
    println("║        Production Async Task Queue with Retry Logic       ║")
    println("╚════════════════════════════════════════════════════════════╝\n")
    
    implicit val ec: ExecutionContext = ExecutionContext.fromExecutor(
      Executors.newFixedThreadPool(8)
    )
    
    val queue = new AsyncTaskQueue(numWorkers = 4)
    val random = new Random()
    
    println("═══════════ Submitting Tasks ═══════════\n")
    
    // Submit various tasks with different priorities
    val tasks = List(
      Task(
        id = "task-1",
        name = "Critical Database Backup",
        priority = Critical,
        work = () => {
          Thread.sleep(1000)
          println(s"  ✓ Completed: Critical Database Backup")
          "Backup successful"
        }
      ),
      Task(
        id = "task-2",
        name = "High Priority Report",
        priority = High,
        work = () => {
          Thread.sleep(800)
          println(s"  ✓ Completed: High Priority Report")
          "Report generated"
        }
      ),
      Task(
        id = "task-3",
        name = "Normal Data Processing",
        priority = Normal,
        work = () => {
          Thread.sleep(500)
          println(s"  ✓ Completed: Normal Data Processing")
          42
        }
      ),
      Task(
        id = "task-4",
        name = "Low Priority Cleanup",
        priority = Low,
        work = () => {
          Thread.sleep(300)
          println(s"  ✓ Completed: Low Priority Cleanup")
          "Cleanup done"
        }
      ),
      Task(
        id = "task-5",
        name = "Flaky Network Request",
        priority = High,
        work = () => {
          if (random.nextDouble() < 0.6) {
            throw new Exception("Network timeout")
          }
          println(s"  ✓ Completed: Flaky Network Request")
          "Network response"
        },
        retryConfig = RetryConfig(maxRetries = 5, initialDelay = 500.millis)
      ),
      Task(
        id = "task-6",
        name = "Fast Computation",
        priority = Normal,
        work = () => {
          Thread.sleep(100)
          println(s"  ✓ Completed: Fast Computation")
          List(1, 2, 3, 4, 5).sum
        }
      )
    )
    
    // Submit all tasks and collect futures
    val futures = tasks.map { task =>
      println(s"Submitted: ${task.name} (${task.priority})")
      task.id -> queue.submit(task)
    }.toMap
    
    println("\n═══════════ Task Execution (Real-time) ═══════════\n")
    
    // Monitor progress
    Thread.sleep(500)
    val monitorThread = new Thread {
      override def run(): Unit = {
        for (_ <- 0 until 6) {
          Thread.sleep(500)
          val stats = queue.getStatistics
          println(f"\n[Monitor] Pending: ${stats.currentPending}%2d | Running: ${stats.currentRunning}%2d | Completed: ${stats.totalCompleted}%2d | Failed: ${stats.totalFailed}%2d")
        }
      }
    }
    monitorThread.start()
    
    // Wait for all tasks to complete
    println("\nWaiting for tasks to complete...\n")
    val results = futures.map { case (id, future) =>
      id -> Await.result(future, 30.seconds)
    }
    
    monitorThread.join()
    
    println("\n\n═══════════ Task Results ═══════════\n")
    
    results.foreach { case (id, result) =>
      result match {
        case TaskSuccess(value, attempts, duration) =>
          println(f"✓ $id: Success after $attempts attempt(s) in ${duration}ms")
          println(f"    Result: $value")
        case TaskFailure(error, attempts, duration) =>
          println(f"✗ $id: Failed after $attempts attempt(s) in ${duration}ms")
          println(f"    Error: ${error.getMessage}")
      }
    }
    
    println("\n═══════════ Final Statistics ═══════════\n")
    
    val finalStats = queue.getStatistics
    println(f"Total Submitted: ${finalStats.totalSubmitted}")
    println(f"Total Completed: ${finalStats.totalCompleted}")
    println(f"Total Failed: ${finalStats.totalFailed}")
    println(f"Average Execution Time: ${finalStats.averageExecutionTime}%.2f ms")
    println(f"Success Rate: ${(finalStats.totalCompleted.toDouble / finalStats.totalSubmitted * 100)}%.1f%%")
    
    // Shutdown
    queue.shutdown(5.seconds)
    ec.asInstanceOf[java.util.concurrent.ExecutorService].shutdown()
    
    println("\n═══════════ Features Demonstrated ═══════════\n")
    println("✓ Priority-based task scheduling")
    println("✓ Asynchronous execution with Futures")
    println("✓ Automatic retry with exponential backoff")
    println("✓ Task monitoring and statistics")
    println("✓ Graceful shutdown")
    println("✓ Thread pool management")
  }
}

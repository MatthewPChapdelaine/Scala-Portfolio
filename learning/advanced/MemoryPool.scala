/**
 * MemoryPool.scala
 * 
 * Object pool pattern implementation with Scala concurrency primitives.
 * Demonstrates efficient resource management and performance benchmarking.
 * 
 * Features:
 * - Generic object pool with configurable size
 * - Thread-safe borrowing and returning of objects
 * - Automatic object lifecycle management
 * - Pool statistics and monitoring
 * - Performance benchmarks comparing pooled vs non-pooled allocation
 * - Multiple pool strategies (blocking, non-blocking, expanding)
 * 
 * Compile: scalac MemoryPool.scala
 * Or use: scala-cli MemoryPool.scala
 * Run: scala MemoryPool
 */

import scala.collection.mutable
import scala.concurrent.{Future, Await, ExecutionContext}
import scala.concurrent.duration._
import scala.util.{Try, Success, Failure}
import java.util.concurrent.{BlockingQueue, LinkedBlockingQueue, TimeUnit, ConcurrentHashMap}
import java.util.concurrent.atomic.AtomicInteger

// ============================================================================
// POOLABLE OBJECT TRAIT
// ============================================================================

/**
 * Trait for objects that can be pooled.
 * Provides lifecycle hooks for initialization and cleanup.
 */
trait Poolable {
  /** Called when object is created or reset */
  def initialize(): Unit = {}
  
  /** Called when object is returned to pool */
  def reset(): Unit = {}
  
  /** Called when object is removed from pool permanently */
  def cleanup(): Unit = {}
}

// ============================================================================
// POOL STATISTICS
// ============================================================================

/**
 * Thread-safe statistics tracker for pool operations.
 */
class PoolStats {
  private val created = new AtomicInteger(0)
  private val borrowed = new AtomicInteger(0)
  private val returned = new AtomicInteger(0)
  private val destroyed = new AtomicInteger(0)
  private val timeouts = new AtomicInteger(0)
  
  def incrementCreated(): Unit = created.incrementAndGet()
  def incrementBorrowed(): Unit = borrowed.incrementAndGet()
  def incrementReturned(): Unit = returned.incrementAndGet()
  def incrementDestroyed(): Unit = destroyed.incrementAndGet()
  def incrementTimeouts(): Unit = timeouts.incrementAndGet()
  
  def getCreated: Int = created.get()
  def getBorrowed: Int = borrowed.get()
  def getReturned: Int = returned.get()
  def getDestroyed: Int = destroyed.get()
  def getTimeouts: Int = timeouts.get()
  
  def reset(): Unit = {
    created.set(0)
    borrowed.set(0)
    returned.set(0)
    destroyed.set(0)
    timeouts.set(0)
  }
  
  override def toString: String = {
    s"""Pool Statistics:
       |  Objects created: ${getCreated}
       |  Objects borrowed: ${getBorrowed}
       |  Objects returned: ${getReturned}
       |  Objects destroyed: ${getDestroyed}
       |  Timeouts: ${getTimeouts}
       |  Currently in use: ${getBorrowed - getReturned}
       |""".stripMargin
  }
}

// ============================================================================
// OBJECT POOL IMPLEMENTATIONS
// ============================================================================

/**
 * Configuration for object pool.
 */
case class PoolConfig(
  minSize: Int = 5,
  maxSize: Int = 10,
  timeout: Duration = 5.seconds,
  validationInterval: Duration = 30.seconds,
  allowExpansion: Boolean = false
)

/**
 * Generic object pool with configurable strategy.
 * Thread-safe implementation using blocking queue.
 */
class ObjectPool[T <: Poolable](
  factory: () => T,
  config: PoolConfig = PoolConfig()
) {
  
  private val available: BlockingQueue[T] = new LinkedBlockingQueue[T](config.maxSize)
  private val inUse = ConcurrentHashMap.newKeySet[T]()
  private val stats = new PoolStats()
  private val totalCreated = new AtomicInteger(0)
  
  // Pre-create minimum number of objects
  for (_ <- 0 until config.minSize) {
    createObject().foreach(available.offer)
  }
  
  /**
   * Create a new poolable object.
   */
  private def createObject(): Option[T] = {
    if (totalCreated.get() >= config.maxSize && !config.allowExpansion) {
      None
    } else {
      Try {
        val obj = factory()
        obj.initialize()
        totalCreated.incrementAndGet()
        stats.incrementCreated()
        obj
      }.toOption
    }
  }
  
  /**
   * Borrow an object from the pool.
   * Blocks until an object is available or timeout occurs.
   */
  def borrow(): Option[T] = {
    // Try to get from available pool
    Option(available.poll(config.timeout.toMillis, TimeUnit.MILLISECONDS)) match {
      case Some(obj) =>
        inUse.add(obj)
        stats.incrementBorrowed()
        Some(obj)
        
      case None =>
        // Try to create new object if expansion is allowed
        if (config.allowExpansion && totalCreated.get() < config.maxSize) {
          createObject() match {
            case Some(obj) =>
              inUse.add(obj)
              stats.incrementBorrowed()
              Some(obj)
            case None =>
              stats.incrementTimeouts()
              None
          }
        } else {
          stats.incrementTimeouts()
          None
        }
    }
  }
  
  /**
   * Return an object to the pool.
   */
  def returnObject(obj: T): Unit = {
    if (inUse.remove(obj)) {
      obj.reset()
      
      if (available.offer(obj)) {
        stats.incrementReturned()
      } else {
        // Pool is full, destroy object
        obj.cleanup()
        totalCreated.decrementAndGet()
        stats.incrementDestroyed()
      }
    }
  }
  
  /**
   * Use an object with automatic return to pool.
   */
  def use[R](f: T => R): Option[R] = {
    borrow().map { obj =>
      try {
        f(obj)
      } finally {
        returnObject(obj)
      }
    }
  }
  
  /**
   * Get current pool statistics.
   */
  def getStats: PoolStats = stats
  
  /**
   * Get number of available objects.
   */
  def availableCount: Int = available.size()
  
  /**
   * Get number of objects in use.
   */
  def inUseCount: Int = inUse.size()
  
  /**
   * Get total number of objects (available + in use).
   */
  def totalCount: Int = totalCreated.get()
  
  /**
   * Shutdown pool and cleanup all objects.
   */
  def shutdown(): Unit = {
    // Cleanup available objects
    var obj = available.poll()
    while (obj != null) {
      obj.cleanup()
      obj = available.poll()
    }
    
    // Cleanup in-use objects (force cleanup)
    inUse.forEach(_.cleanup())
    inUse.clear()
    
    totalCreated.set(0)
  }
  
  override def toString: String = {
    s"ObjectPool(available=$availableCount, inUse=$inUseCount, total=$totalCount)"
  }
}

// ============================================================================
// EXAMPLE POOLABLE OBJECTS
// ============================================================================

/**
 * Example: Expensive database connection object.
 */
class DatabaseConnection extends Poolable {
  private var connectionId: String = _
  private var isConnected: Boolean = false
  
  override def initialize(): Unit = {
    connectionId = java.util.UUID.randomUUID().toString
    // Simulate expensive connection
    Thread.sleep(10)
    isConnected = true
  }
  
  override def reset(): Unit = {
    // Clear any state
  }
  
  override def cleanup(): Unit = {
    isConnected = false
  }
  
  def executeQuery(query: String): String = {
    if (!isConnected) throw new Exception("Connection not established")
    s"[$connectionId] Executed: $query"
  }
  
  def getId: String = connectionId
}

/**
 * Example: Buffer object for data processing.
 */
class ByteBuffer(size: Int = 1024) extends Poolable {
  private val buffer = new Array[Byte](size)
  private var position = 0
  
  override def reset(): Unit = {
    position = 0
    java.util.Arrays.fill(buffer, 0.toByte)
  }
  
  def write(data: Array[Byte]): Unit = {
    System.arraycopy(data, 0, buffer, position, Math.min(data.length, buffer.length - position))
    position += data.length
  }
  
  def read(): Array[Byte] = {
    val result = new Array[Byte](position)
    System.arraycopy(buffer, 0, result, 0, position)
    result
  }
  
  def size: Int = buffer.length
}

/**
 * Example: Worker thread object.
 */
class Worker extends Poolable {
  private var workerId: Int = _
  private var tasksCompleted: Int = 0
  
  override def initialize(): Unit = {
    workerId = scala.util.Random.nextInt(10000)
    tasksCompleted = 0
  }
  
  override def reset(): Unit = {
    // Keep statistics
  }
  
  def doWork(task: String): String = {
    // Simulate work
    Thread.sleep(1)
    tasksCompleted += 1
    s"Worker-$workerId completed: $task (total: $tasksCompleted)"
  }
  
  def getId: Int = workerId
}

// ============================================================================
// BENCHMARKING
// ============================================================================

object Benchmark {
  
  /**
   * Measure execution time of a code block.
   */
  def measure[R](name: String)(block: => R): (R, Long) = {
    val start = System.nanoTime()
    val result = block
    val elapsed = (System.nanoTime() - start) / 1_000_000 // Convert to milliseconds
    (result, elapsed)
  }
  
  /**
   * Run benchmark with multiple iterations.
   */
  def benchmark(name: String, iterations: Int)(block: => Unit): Unit = {
    println(s"\n$name")
    println("-" * 60)
    
    // Warmup
    for (_ <- 0 until Math.min(iterations / 10, 100)) {
      block
    }
    
    // Actual benchmark
    val times = mutable.ArrayBuffer[Long]()
    for (_ <- 0 until iterations) {
      val start = System.nanoTime()
      block
      times += (System.nanoTime() - start) / 1_000_000
    }
    
    val avg = times.sum / times.length
    val min = times.min
    val max = times.max
    val median = times.sorted.apply(times.length / 2)
    
    println(f"  Iterations: $iterations")
    println(f"  Average: $avg ms")
    println(f"  Median: $median ms")
    println(f"  Min: $min ms")
    println(f"  Max: $max ms")
  }
  
  /**
   * Compare pooled vs non-pooled object creation.
   */
  def comparePooledVsNonPooled(): Unit = {
    println("\n" + "=" * 70)
    println("POOLED VS NON-POOLED COMPARISON")
    println("=" * 70)
    
    val iterations = 1000
    val pool = new ObjectPool[DatabaseConnection](
      () => new DatabaseConnection(),
      PoolConfig(minSize = 10, maxSize = 20)
    )
    
    // Non-pooled benchmark
    val (_, nonPooledTime) = measure("Non-pooled creation") {
      for (_ <- 0 until iterations) {
        val conn = new DatabaseConnection()
        conn.initialize()
        conn.executeQuery("SELECT * FROM users")
        conn.cleanup()
      }
    }
    
    // Pooled benchmark
    val (_, pooledTime) = measure("Pooled creation") {
      for (_ <- 0 until iterations) {
        pool.use { conn =>
          conn.executeQuery("SELECT * FROM users")
        }
      }
    }
    
    println(f"\nResults:")
    println(f"  Non-pooled: $nonPooledTime ms")
    println(f"  Pooled: $pooledTime ms")
    println(f"  Speedup: ${nonPooledTime.toDouble / pooledTime}x")
    println(f"\n${pool.getStats}")
    
    pool.shutdown()
  }
  
  /**
   * Test concurrent access to pool.
   */
  def testConcurrentAccess()(implicit ec: ExecutionContext): Unit = {
    println("\n" + "=" * 70)
    println("CONCURRENT ACCESS TEST")
    println("=" * 70)
    
    val pool = new ObjectPool[Worker](
      () => new Worker(),
      PoolConfig(minSize = 5, maxSize = 10, allowExpansion = true)
    )
    
    val numThreads = 20
    val tasksPerThread = 50
    
    val (_, time) = measure("Concurrent execution") {
      val futures = (1 to numThreads).map { threadId =>
        Future {
          for (taskId <- 1 to tasksPerThread) {
            pool.use { worker =>
              worker.doWork(s"Thread-$threadId-Task-$taskId")
            }
          }
        }
      }
      
      Await.result(Future.sequence(futures), 30.seconds)
    }
    
    println(f"\nResults:")
    println(f"  Threads: $numThreads")
    println(f"  Tasks per thread: $tasksPerThread")
    println(f"  Total tasks: ${numThreads * tasksPerThread}")
    println(f"  Time: $time ms")
    println(f"  Throughput: ${(numThreads * tasksPerThread * 1000.0) / time}%.2f tasks/sec")
    println(f"\n${pool.getStats}")
    println(f"Pool state: $pool")
    
    pool.shutdown()
  }
  
  /**
   * Memory allocation benchmark.
   */
  def benchmarkMemoryAllocation(): Unit = {
    println("\n" + "=" * 70)
    println("MEMORY ALLOCATION BENCHMARK")
    println("=" * 70)
    
    val pool = new ObjectPool[ByteBuffer](
      () => new ByteBuffer(4096),
      PoolConfig(minSize = 50, maxSize = 100)
    )
    
    val data = "Hello, World!".getBytes
    val iterations = 10000
    
    // Non-pooled
    benchmark("Non-pooled buffer allocation", iterations) {
      val buffer = new ByteBuffer(4096)
      buffer.initialize()
      buffer.write(data)
      val result = buffer.read()
      buffer.cleanup()
    }
    
    // Pooled
    benchmark("Pooled buffer allocation", iterations) {
      pool.use { buffer =>
        buffer.write(data)
        val result = buffer.read()
      }
    }
    
    println(f"\n${pool.getStats}")
    pool.shutdown()
  }
}

// ============================================================================
// MAIN DEMO
// ============================================================================

object MemoryPool extends App {
  
  implicit val ec: ExecutionContext = ExecutionContext.global
  
  println("=" * 70)
  println("OBJECT POOL PATTERN DEMONSTRATION")
  println("=" * 70)
  
  // ==========================================================================
  // 1. Basic Pool Usage
  // ==========================================================================
  
  println("\n1. BASIC POOL USAGE")
  println("-" * 70)
  
  val connectionPool = new ObjectPool[DatabaseConnection](
    () => new DatabaseConnection(),
    PoolConfig(minSize = 3, maxSize = 5)
  )
  
  println(s"Initial pool state: $connectionPool")
  
  // Borrow and use connections
  println("\nBorrowing connections:")
  val conn1 = connectionPool.borrow()
  println(s"  Borrowed connection 1: ${conn1.map(_.getId).getOrElse("None")}")
  
  val conn2 = connectionPool.borrow()
  println(s"  Borrowed connection 2: ${conn2.map(_.getId).getOrElse("None")}")
  
  println(s"\nPool state after borrowing: $connectionPool")
  
  // Use connection
  conn1.foreach { conn =>
    println(s"\n  ${conn.executeQuery("SELECT * FROM users")}")
  }
  
  // Return connections
  println("\nReturning connections:")
  conn1.foreach(connectionPool.returnObject)
  println(s"  Returned connection 1")
  
  conn2.foreach(connectionPool.returnObject)
  println(s"  Returned connection 2")
  
  println(s"\nPool state after returning: $connectionPool")
  
  // Using automatic resource management
  println("\nUsing automatic resource management:")
  connectionPool.use { conn =>
    println(s"  ${conn.executeQuery("SELECT * FROM products")}")
  }
  
  println(s"\n${connectionPool.getStats}")
  
  // ==========================================================================
  // 2. Pool Expansion
  // ==========================================================================
  
  println("\n2. POOL EXPANSION TEST")
  println("-" * 70)
  
  val expandingPool = new ObjectPool[Worker](
    () => new Worker(),
    PoolConfig(minSize = 2, maxSize = 5, allowExpansion = true)
  )
  
  println(s"Initial: $expandingPool")
  
  val workers = (1 to 4).flatMap(_ => expandingPool.borrow())
  println(s"After borrowing 4 workers: $expandingPool")
  
  workers.foreach(expandingPool.returnObject)
  println(s"After returning all: $expandingPool")
  
  expandingPool.shutdown()
  
  // ==========================================================================
  // 3. Timeout Handling
  // ==========================================================================
  
  println("\n3. TIMEOUT HANDLING")
  println("-" * 70)
  
  val smallPool = new ObjectPool[Worker](
    () => new Worker(),
    PoolConfig(minSize = 2, maxSize = 2, timeout = 1.second, allowExpansion = false)
  )
  
  // Borrow all available objects
  val w1 = smallPool.borrow()
  val w2 = smallPool.borrow()
  println(s"Borrowed 2 workers: $smallPool")
  
  // Try to borrow when pool is exhausted
  println("Attempting to borrow (should timeout)...")
  val w3 = smallPool.borrow()
  println(s"  Result: ${if (w3.isDefined) "Success" else "Timeout"}")
  
  println(s"\n${smallPool.getStats}")
  
  w1.foreach(smallPool.returnObject)
  w2.foreach(smallPool.returnObject)
  smallPool.shutdown()
  
  // ==========================================================================
  // 4. Performance Benchmarks
  // ==========================================================================
  
  connectionPool.shutdown()
  
  Benchmark.comparePooledVsNonPooled()
  Benchmark.testConcurrentAccess()
  Benchmark.benchmarkMemoryAllocation()
  
  println("\n" + "=" * 70)
  println("All demonstrations completed!")
  println("=" * 70)
}

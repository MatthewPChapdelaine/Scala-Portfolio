/**
 * DatabaseORM.scala
 * 
 * A simple Object-Relational Mapping (ORM) framework with:
 * - Connection pooling
 * - CRUD operations
 * - Query builder with method chaining
 * - Transaction support
 * - Type-safe queries using Scala features
 * 
 * This implementation uses an in-memory database simulation
 * but demonstrates patterns applicable to real databases.
 * 
 * Compile: scalac DatabaseORM.scala
 * Or use: scala-cli DatabaseORM.scala
 * Run: scala DatabaseORM
 */

import scala.collection.mutable
import scala.util.{Try, Success, Failure}
import java.sql.{Connection => JdbcConnection, DriverManager, ResultSet, PreparedStatement}
import java.util.concurrent.{BlockingQueue, LinkedBlockingQueue, TimeUnit}

// ============================================================================
// CONNECTION POOLING
// ============================================================================

/**
 * Connection pool for managing database connections.
 * Implements object pool pattern for efficient resource management.
 */
class ConnectionPool(
  jdbcUrl: String,
  username: String,
  password: String,
  poolSize: Int = 10,
  timeout: Long = 5000
) {
  
  private val availableConnections: BlockingQueue[JdbcConnection] = new LinkedBlockingQueue[JdbcConnection](poolSize)
  private val allConnections = mutable.Set[JdbcConnection]()
  
  // Initialize pool
  for (_ <- 0 until poolSize) {
    val conn = createConnection()
    availableConnections.put(conn)
    allConnections += conn
  }
  
  private def createConnection(): JdbcConnection = {
    // In real implementation, this would create actual JDBC connection
    // For demo, we'll use H2 in-memory database
    DriverManager.getConnection(jdbcUrl, username, password)
  }
  
  def getConnection: Try[JdbcConnection] = Try {
    Option(availableConnections.poll(timeout, TimeUnit.MILLISECONDS)) match {
      case Some(conn) if !conn.isClosed => conn
      case Some(conn) => 
        allConnections -= conn
        val newConn = createConnection()
        allConnections += newConn
        newConn
      case None => throw new Exception("Connection pool timeout")
    }
  }
  
  def releaseConnection(conn: JdbcConnection): Unit = {
    if (allConnections.contains(conn) && !conn.isClosed) {
      availableConnections.put(conn)
    }
  }
  
  def closeAll(): Unit = {
    allConnections.foreach { conn =>
      Try(conn.close())
    }
    availableConnections.clear()
    allConnections.clear()
  }
}

// ============================================================================
// ENTITY AND MAPPING
// ============================================================================

/** Base trait for database entities */
trait Entity {
  def id: Option[Long]
}

/** Table metadata */
case class TableMetadata(
  name: String,
  columns: List[String],
  primaryKey: String = "id"
)

/** Column definition */
sealed trait ColumnType
object ColumnType {
  case object Integer extends ColumnType
  case object Long extends ColumnType
  case object String extends ColumnType
  case object Double extends ColumnType
  case object Boolean extends ColumnType
  case object Timestamp extends ColumnType
}

case class Column(name: String, columnType: ColumnType, nullable: Boolean = false)

// ============================================================================
// QUERY BUILDER
// ============================================================================

/** Query builder for type-safe SQL generation */
class QueryBuilder(tableName: String) {
  private var selectColumns: List[String] = List("*")
  private var whereConditions: List[String] = List.empty
  private var orderByColumns: List[(String, String)] = List.empty
  private var limitValue: Option[Int] = None
  private var offsetValue: Option[Int] = None
  private val parameters = mutable.ListBuffer[Any]()
  
  def select(columns: String*): QueryBuilder = {
    selectColumns = columns.toList
    this
  }
  
  def where(condition: String, params: Any*): QueryBuilder = {
    whereConditions = whereConditions :+ condition
    parameters ++= params
    this
  }
  
  def orderBy(column: String, direction: String = "ASC"): QueryBuilder = {
    orderByColumns = orderByColumns :+ (column, direction)
    this
  }
  
  def limit(n: Int): QueryBuilder = {
    limitValue = Some(n)
    this
  }
  
  def offset(n: Int): QueryBuilder = {
    offsetValue = Some(n)
    this
  }
  
  def build(): (String, List[Any]) = {
    val select = s"SELECT ${selectColumns.mkString(", ")} FROM $tableName"
    
    val where = if (whereConditions.nonEmpty) {
      s" WHERE ${whereConditions.mkString(" AND ")}"
    } else ""
    
    val orderBy = if (orderByColumns.nonEmpty) {
      val orders = orderByColumns.map { case (col, dir) => s"$col $dir" }.mkString(", ")
      s" ORDER BY $orders"
    } else ""
    
    val limit = limitValue.map(n => s" LIMIT $n").getOrElse("")
    val offset = offsetValue.map(n => s" OFFSET $n").getOrElse("")
    
    (select + where + orderBy + limit + offset, parameters.toList)
  }
  
  def buildInsert(columns: List[String]): (String, Int) = {
    val cols = columns.mkString(", ")
    val placeholders = columns.map(_ => "?").mkString(", ")
    (s"INSERT INTO $tableName ($cols) VALUES ($placeholders)", columns.length)
  }
  
  def buildUpdate(columns: List[String]): String = {
    val sets = columns.map(c => s"$c = ?").mkString(", ")
    val where = if (whereConditions.nonEmpty) {
      s" WHERE ${whereConditions.mkString(" AND ")}"
    } else ""
    s"UPDATE $tableName SET $sets$where"
  }
  
  def buildDelete(): String = {
    val where = if (whereConditions.nonEmpty) {
      s" WHERE ${whereConditions.mkString(" AND ")}"
    } else ""
    s"DELETE FROM $tableName$where"
  }
}

// ============================================================================
// REPOSITORY PATTERN
// ============================================================================

/** Base repository trait for CRUD operations */
trait Repository[T <: Entity] {
  
  def tableName: String
  def pool: ConnectionPool
  
  /** Convert ResultSet to entity */
  def fromResultSet(rs: ResultSet): T
  
  /** Convert entity to column values */
  def toValues(entity: T): Map[String, Any]
  
  /** Find entity by ID */
  def findById(id: Long): Try[Option[T]] = {
    pool.getConnection.flatMap { conn =>
      Try {
        val stmt = conn.prepareStatement(s"SELECT * FROM $tableName WHERE id = ?")
        stmt.setLong(1, id)
        val rs = stmt.executeQuery()
        
        val result = if (rs.next()) Some(fromResultSet(rs)) else None
        
        rs.close()
        stmt.close()
        result
      }.transform(
        success => { pool.releaseConnection(conn); Success(success) },
        failure => { pool.releaseConnection(conn); Failure(failure) }
      )
    }
  }
  
  /** Find all entities */
  def findAll(limit: Int = 100): Try[List[T]] = {
    pool.getConnection.flatMap { conn =>
      Try {
        val stmt = conn.prepareStatement(s"SELECT * FROM $tableName LIMIT ?")
        stmt.setInt(1, limit)
        val rs = stmt.executeQuery()
        
        val results = mutable.ListBuffer[T]()
        while (rs.next()) {
          results += fromResultSet(rs)
        }
        
        rs.close()
        stmt.close()
        results.toList
      }.transform(
        success => { pool.releaseConnection(conn); Success(success) },
        failure => { pool.releaseConnection(conn); Failure(failure) }
      )
    }
  }
  
  /** Save entity (insert or update) */
  def save(entity: T): Try[T] = {
    entity.id match {
      case Some(id) => update(entity)
      case None => insert(entity)
    }
  }
  
  /** Insert new entity */
  def insert(entity: T): Try[T]
  
  /** Update existing entity */
  def update(entity: T): Try[T]
  
  /** Delete entity by ID */
  def delete(id: Long): Try[Boolean] = {
    pool.getConnection.flatMap { conn =>
      Try {
        val stmt = conn.prepareStatement(s"DELETE FROM $tableName WHERE id = ?")
        stmt.setLong(1, id)
        val affected = stmt.executeUpdate()
        stmt.close()
        affected > 0
      }.transform(
        success => { pool.releaseConnection(conn); Success(success) },
        failure => { pool.releaseConnection(conn); Failure(failure) }
      )
    }
  }
  
  /** Execute custom query */
  def query(builder: QueryBuilder): Try[List[T]] = {
    pool.getConnection.flatMap { conn =>
      Try {
        val (sql, params) = builder.build()
        val stmt = conn.prepareStatement(sql)
        
        // Set parameters
        params.zipWithIndex.foreach { case (param, idx) =>
          param match {
            case s: String => stmt.setString(idx + 1, s)
            case i: Int => stmt.setInt(idx + 1, i)
            case l: Long => stmt.setLong(idx + 1, l)
            case d: Double => stmt.setDouble(idx + 1, d)
            case b: Boolean => stmt.setBoolean(idx + 1, b)
            case _ => stmt.setObject(idx + 1, param)
          }
        }
        
        val rs = stmt.executeQuery()
        val results = mutable.ListBuffer[T]()
        while (rs.next()) {
          results += fromResultSet(rs)
        }
        
        rs.close()
        stmt.close()
        results.toList
      }.transform(
        success => { pool.releaseConnection(conn); Success(success) },
        failure => { pool.releaseConnection(conn); Failure(failure) }
      )
    }
  }
}

// ============================================================================
// TRANSACTION SUPPORT
// ============================================================================

/** Transaction manager */
class Transaction(conn: JdbcConnection) {
  conn.setAutoCommit(false)
  
  private var committed = false
  private var rolledBack = false
  
  def commit(): Try[Unit] = Try {
    if (!rolledBack) {
      conn.commit()
      committed = true
    }
  }
  
  def rollback(): Try[Unit] = Try {
    if (!committed) {
      conn.rollback()
      rolledBack = true
    }
  }
  
  def close(): Unit = {
    if (!committed && !rolledBack) {
      Try(conn.rollback())
    }
    Try(conn.setAutoCommit(true))
  }
}

/** Transaction support trait */
trait TransactionSupport {
  def pool: ConnectionPool
  
  def withTransaction[A](f: JdbcConnection => A): Try[A] = {
    pool.getConnection.flatMap { conn =>
      val tx = new Transaction(conn)
      Try {
        val result = f(conn)
        tx.commit()
        result
      }.recoverWith { case ex =>
        tx.rollback()
        Failure(ex)
      }.transform(
        success => { tx.close(); pool.releaseConnection(conn); Success(success) },
        failure => { tx.close(); pool.releaseConnection(conn); Failure(failure) }
      )
    }
  }
}

// ============================================================================
// DEMO: USER MANAGEMENT SYSTEM
// ============================================================================

/** User entity */
case class User(
  id: Option[Long],
  username: String,
  email: String,
  age: Int,
  active: Boolean = true
) extends Entity

/** User repository */
class UserRepository(val pool: ConnectionPool) extends Repository[User] with TransactionSupport {
  
  override val tableName = "users"
  
  // Initialize table
  pool.getConnection.foreach { conn =>
    Try {
      val stmt = conn.createStatement()
      stmt.execute(
        """
        |CREATE TABLE IF NOT EXISTS users (
        |  id BIGINT AUTO_INCREMENT PRIMARY KEY,
        |  username VARCHAR(255) NOT NULL,
        |  email VARCHAR(255) NOT NULL,
        |  age INT NOT NULL,
        |  active BOOLEAN NOT NULL
        |)
        """.stripMargin
      )
      stmt.close()
    }
    pool.releaseConnection(conn)
  }
  
  override def fromResultSet(rs: ResultSet): User = {
    User(
      id = Some(rs.getLong("id")),
      username = rs.getString("username"),
      email = rs.getString("email"),
      age = rs.getInt("age"),
      active = rs.getBoolean("active")
    )
  }
  
  override def toValues(user: User): Map[String, Any] = Map(
    "username" -> user.username,
    "email" -> user.email,
    "age" -> user.age,
    "active" -> user.active
  )
  
  override def insert(user: User): Try[User] = {
    pool.getConnection.flatMap { conn =>
      Try {
        val stmt = conn.prepareStatement(
          "INSERT INTO users (username, email, age, active) VALUES (?, ?, ?, ?)",
          PreparedStatement.RETURN_GENERATED_KEYS
        )
        stmt.setString(1, user.username)
        stmt.setString(2, user.email)
        stmt.setInt(3, user.age)
        stmt.setBoolean(4, user.active)
        
        stmt.executeUpdate()
        val keys = stmt.getGeneratedKeys
        val id = if (keys.next()) keys.getLong(1) else throw new Exception("No ID generated")
        
        keys.close()
        stmt.close()
        user.copy(id = Some(id))
      }.transform(
        success => { pool.releaseConnection(conn); Success(success) },
        failure => { pool.releaseConnection(conn); Failure(failure) }
      )
    }
  }
  
  override def update(user: User): Try[User] = {
    user.id match {
      case Some(id) =>
        pool.getConnection.flatMap { conn =>
          Try {
            val stmt = conn.prepareStatement(
              "UPDATE users SET username = ?, email = ?, age = ?, active = ? WHERE id = ?"
            )
            stmt.setString(1, user.username)
            stmt.setString(2, user.email)
            stmt.setInt(3, user.age)
            stmt.setBoolean(4, user.active)
            stmt.setLong(5, id)
            
            stmt.executeUpdate()
            stmt.close()
            user
          }.transform(
            success => { pool.releaseConnection(conn); Success(success) },
            failure => { pool.releaseConnection(conn); Failure(failure) }
          )
        }
      case None => Failure(new Exception("Cannot update user without ID"))
    }
  }
  
  def findByUsername(username: String): Try[Option[User]] = {
    val builder = new QueryBuilder(tableName)
      .where("username = ?", username)
      .limit(1)
    
    query(builder).map(_.headOption)
  }
  
  def findActive(): Try[List[User]] = {
    val builder = new QueryBuilder(tableName)
      .where("active = ?", true)
      .orderBy("username", "ASC")
    
    query(builder)
  }
}

// ============================================================================
// MAIN DEMO
// ============================================================================

object DatabaseORM extends App {
  
  println("=" * 70)
  println("DATABASE ORM DEMO")
  println("=" * 70)
  
  // Setup H2 in-memory database
  Class.forName("org.h2.Driver")
  val pool = new ConnectionPool(
    jdbcUrl = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
    username = "sa",
    password = "",
    poolSize = 5
  )
  
  val userRepo = new UserRepository(pool)
  
  println("\n1. Creating users...")
  val users = List(
    User(None, "alice", "alice@example.com", 25),
    User(None, "bob", "bob@example.com", 30),
    User(None, "charlie", "charlie@example.com", 35),
    User(None, "diana", "diana@example.com", 28, active = false)
  )
  
  val savedUsers = users.map { user =>
    userRepo.insert(user) match {
      case Success(saved) =>
        println(s"  Created: ${saved.username} (ID: ${saved.id.get})")
        saved
      case Failure(ex) =>
        println(s"  Error creating ${user.username}: ${ex.getMessage}")
        user
    }
  }
  
  println("\n2. Finding all users...")
  userRepo.findAll() match {
    case Success(allUsers) =>
      allUsers.foreach { user =>
        val status = if (user.active) "active" else "inactive"
        println(s"  [${user.id.get}] ${user.username} - ${user.email} (${user.age}yo, $status)")
      }
    case Failure(ex) =>
      println(s"  Error: ${ex.getMessage}")
  }
  
  println("\n3. Finding user by username...")
  userRepo.findByUsername("bob") match {
    case Success(Some(user)) =>
      println(s"  Found: ${user.username} - ${user.email}")
    case Success(None) =>
      println("  User not found")
    case Failure(ex) =>
      println(s"  Error: ${ex.getMessage}")
  }
  
  println("\n4. Finding active users...")
  userRepo.findActive() match {
    case Success(activeUsers) =>
      println(s"  Found ${activeUsers.length} active users:")
      activeUsers.foreach(u => println(s"    - ${u.username}"))
    case Failure(ex) =>
      println(s"  Error: ${ex.getMessage}")
  }
  
  println("\n5. Updating user...")
  savedUsers.headOption.foreach { user =>
    val updated = user.copy(age = 26, email = "alice.updated@example.com")
    userRepo.update(updated) match {
      case Success(u) =>
        println(s"  Updated: ${u.username} - new age: ${u.age}, new email: ${u.email}")
      case Failure(ex) =>
        println(s"  Error: ${ex.getMessage}")
    }
  }
  
  println("\n6. Custom query with QueryBuilder...")
  val builder = new QueryBuilder("users")
    .where("age > ?", 28)
    .orderBy("age", "DESC")
    .limit(2)
  
  userRepo.query(builder) match {
    case Success(results) =>
      println(s"  Found ${results.length} users older than 28:")
      results.foreach(u => println(s"    - ${u.username} (${u.age}yo)"))
    case Failure(ex) =>
      println(s"  Error: ${ex.getMessage}")
  }
  
  println("\n7. Transaction example...")
  val result = userRepo.withTransaction { conn =>
    // Multiple operations in one transaction
    val stmt1 = conn.prepareStatement("UPDATE users SET age = age + 1 WHERE active = true")
    stmt1.executeUpdate()
    stmt1.close()
    
    val stmt2 = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE active = true")
    val rs = stmt2.executeQuery()
    rs.next()
    val count = rs.getInt(1)
    rs.close()
    stmt2.close()
    
    println(s"  Incremented age for $count active users in transaction")
    count
  }
  
  result match {
    case Success(count) => println(s"  Transaction completed successfully ($count users affected)")
    case Failure(ex) => println(s"  Transaction failed: ${ex.getMessage}")
  }
  
  println("\n8. Deleting user...")
  savedUsers.lastOption.flatMap(_.id).foreach { id =>
    userRepo.delete(id) match {
      case Success(true) => println(s"  Deleted user with ID: $id")
      case Success(false) => println(s"  User with ID $id not found")
      case Failure(ex) => println(s"  Error: ${ex.getMessage}")
    }
  }
  
  println("\n9. Final user count...")
  userRepo.findAll() match {
    case Success(allUsers) =>
      println(s"  Total users in database: ${allUsers.length}")
    case Failure(ex) =>
      println(s"  Error: ${ex.getMessage}")
  }
  
  // Cleanup
  pool.closeAll()
  
  println("\n" + "=" * 70)
  println("ORM Demo completed!")
  println("=" * 70)
}

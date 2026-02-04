// JSON Parser - Parse, manipulate, validate and write JSON data
//
// Compile: scalac JSONParser.scala
// Run: scala JSONParser

case class User(id: Int, var name: String, var email: String, var age: Int)

object JSONParser {
  def validateEmail(email: String): Boolean = {
    email.contains("@") && email.contains(".")
  }
  
  def validateUser(user: User): Option[String] = {
    if (user.id <= 0) Some("Invalid user ID")
    else if (user.name.isEmpty) Some("Name cannot be empty")
    else if (!validateEmail(user.email)) Some("Invalid email format")
    else if (user.age < 0) Some("Invalid age")
    else None
  }
  
  def userToJSON(user: User): String = {
    s"""{"id":${user.id},"name":"${user.name}","email":"${user.email}","age":${user.age}}"""
  }
  
  def usersToJSON(users: List[User]): String = {
    "[\n  " + users.map(userToJSON).mkString(",\n  ") + "\n]"
  }
  
  def manipulateData(users: List[User]): (List[User], List[User]) = {
    // Add new user
    val withNew = users :+ User(4, "Diana", "diana@example.com", 31)
    
    // Update existing user
    withNew.find(_.id == 2).foreach(_.age = 36)
    
    // Filter users over 30
    val filtered = withNew.filter(_.age > 30)
    
    // Sort by age
    val sorted = withNew.sortBy(_.age)
    
    (sorted, filtered)
  }
  
  def main(args: Array[String]): Unit = {
    println("=== JSON Parser Demo ===\n")
    
    val users = List(
      User(1, "Alice", "alice@example.com", 28),
      User(2, "Bob", "bob@example.com", 35),
      User(3, "Charlie", "charlie@example.com", 42)
    )
    
    // Validate users
    println("Validating users:")
    users.foreach { user =>
      validateUser(user) match {
        case Some(error) => println(s"  ✗ User ${user.id}: $error")
        case None => println(s"  ✓ User ${user.id}: Valid")
      }
    }
    println()
    
    // Show JSON
    println("JSON representation:")
    println(usersToJSON(users))
    println()
    
    // Manipulate data
    println("Manipulating data...")
    val (sorted, filtered) = manipulateData(users)
    println("✓ Data manipulated\n")
    
    // Show results
    println("Users over 30:")
    filtered.foreach(u => println(s"  - ${u.name} (age: ${u.age})"))
    
    println("\n✓ Demo complete")
  }
}

// Data Structures - Linked List, Binary Search Tree, Hash Map
//
// Run: scala DataStructures.scala

class LinkedList[T] {
  private case class Node(value: T, var next: Option[Node] = None)
  private var head: Option[Node] = None
  
  def append(value: T): Unit = {
    val newNode = Node(value)
    head match {
      case None => head = Some(newNode)
      case Some(h) =>
        var current = h
        while (current.next.isDefined) {
          current = current.next.get
        }
        current.next = Some(newNode)
    }
  }
  
  def prepend(value: T): Unit = {
    val newNode = Node(value, head)
    head = Some(newNode)
  }
  
  def find(value: T): Boolean = {
    var current = head
    while (current.isDefined) {
      if (current.get.value == value) return true
      current = current.get.next
    }
    false
  }
  
  def toList: List[T] = {
    var result = List[T]()
    var current = head
    while (current.isDefined) {
      result = result :+ current.get.value
      current = current.get.next
    }
    result
  }
}

class BinarySearchTree[T <% Ordered[T]] {
  private case class Node(value: T, var left: Option[Node] = None, var right: Option[Node] = None)
  private var root: Option[Node] = None
  
  def insert(value: T): Unit = {
    def insertNode(node: Option[Node], value: T): Node = node match {
      case None => Node(value)
      case Some(n) =>
        if (value < n.value) n.left = Some(insertNode(n.left, value))
        else if (value > n.value) n.right = Some(insertNode(n.right, value))
        n
    }
    root = Some(insertNode(root, value))
  }
  
  def search(value: T): Boolean = {
    def searchNode(node: Option[Node], value: T): Boolean = node match {
      case None => false
      case Some(n) =>
        if (value == n.value) true
        else if (value < n.value) searchNode(n.left, value)
        else searchNode(n.right, value)
    }
    searchNode(root, value)
  }
  
  def inorderTraversal: List[T] = {
    def inorder(node: Option[Node]): List[T] = node match {
      case None => List()
      case Some(n) => inorder(n.left) ++ List(n.value) ++ inorder(n.right)
    }
    inorder(root)
  }
}

object DataStructures {
  def main(args: Array[String]): Unit = {
    println("=== Data Structures Demo ===\n")
    
    // Linked List
    println("1. Linked List:")
    val list = new LinkedList[Int]()
    list.append(10)
    list.append(20)
    list.append(30)
    list.prepend(5)
    println(s"   List: ${list.toList.mkString(" -> ")}")
    println(s"   Find 20: ${if (list.find(20)) "Found" else "Not found"}\n")
    
    // BST
    println("2. Binary Search Tree:")
    val bst = new BinarySearchTree[Int]()
    val values = List(50, 30, 70, 20, 40, 60, 80)
    values.foreach(bst.insert)
    println(s"   Inserted: ${values.mkString(", ")}")
    println(s"   Inorder: ${bst.inorderTraversal.mkString(", ")}")
    println(s"   Search 40: ${if (bst.search(40)) "Found" else "Not found"}\n")
    
    // HashMap (using Scala's built-in)
    println("3. Hash Map:")
    var map = Map[String, String]()
    map += ("name" -> "Alice")
    map += ("age" -> "28")
    map += ("city" -> "New York")
    println(s"   Size: ${map.size}")
    println(s"   Get 'name': ${map("name")}")
    map -= "age"
    println(s"   After remove, size: ${map.size}")
    
    println("\n✓ Demo complete")
  }
}

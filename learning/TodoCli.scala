#!/usr/bin/env scala
/*
 * TODO CLI - Simple task manager
 * Compile: scalac TodoCli.scala
 * Run: scala TodoCli or scala TodoCli.scala
 */

import scala.io.{Source, StdIn}
import scala.util.{Try, Success, Failure}
import java.io.{File, PrintWriter, FileNotFoundException}

case class Todo(task: String, done: Boolean = false)

object TodoCli extends App {
  val TODO_FILE = "todos.txt"
  
  def loadTodos(): List[Todo] = {
    Try(Source.fromFile(TODO_FILE)) match {
      case Success(source) =>
        try {
          source.getLines().map { line =>
            val parts = line.split("\\|", 2)
            if (parts.length == 2) {
              Todo(parts(1), parts(0) == "1")
            } else {
              Todo("", false)
            }
          }.filter(_.task.nonEmpty).toList
        } finally {
          source.close()
        }
      case Failure(_) => List.empty[Todo]
    }
  }
  
  def saveTodos(todos: List[Todo]): Unit = {
    val writer = new PrintWriter(new File(TODO_FILE))
    try {
      todos.foreach { todo =>
        val done = if (todo.done) "1" else "0"
        writer.println(s"$done|${todo.task}")
      }
    } finally {
      writer.close()
    }
  }
  
  def listTodos(todos: List[Todo]): Unit = {
    if (todos.isEmpty) {
      println("No tasks yet!")
    } else {
      println("\n=== Your Tasks ===")
      todos.zipWithIndex.foreach { case (todo, i) =>
        val status = if (todo.done) "X" else " "
        println(s"${i + 1}. [$status] ${todo.task}")
      }
    }
  }
  
  def addTodo(todos: List[Todo], task: String): List[Todo] = {
    val newTodos = todos :+ Todo(task, false)
    saveTodos(newTodos)
    println(s"Added: $task")
    newTodos
  }
  
  def completeTodo(todos: List[Todo], index: Int): List[Todo] = {
    if (index > 0 && index <= todos.length) {
      val newTodos = todos.updated(index - 1, todos(index - 1).copy(done = true))
      saveTodos(newTodos)
      println(s"Completed: ${newTodos(index - 1).task}")
      newTodos
    } else {
      println("Invalid task number")
      todos
    }
  }
  
  def loop(todos: List[Todo]): Unit = {
    println("\n=== TODO CLI ===")
    println("1. List tasks")
    println("2. Add task")
    println("3. Complete task")
    println("4. Exit")
    
    print("\nChoice: ")
    val choice = StdIn.readLine()
    
    choice match {
      case "1" =>
        listTodos(todos)
        loop(todos)
      case "2" =>
        print("Enter task: ")
        val task = StdIn.readLine()
        loop(addTodo(todos, task))
      case "3" =>
        listTodos(todos)
        print("Task number to complete: ")
        val numStr = StdIn.readLine()
        Try(numStr.toInt) match {
          case Success(num) =>
            loop(completeTodo(todos, num))
          case Failure(_) =>
            println("Invalid number")
            loop(todos)
        }
      case "4" =>
        println("Goodbye!")
      case _ =>
        println("Invalid choice")
        loop(todos)
    }
  }
  
  val todos = loadTodos()
  loop(todos)
}

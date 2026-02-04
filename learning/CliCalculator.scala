#!/usr/bin/env scala
/*
 * CLI Calculator - Perform basic arithmetic operations
 * Compile: scalac CliCalculator.scala
 * Run: scala CliCalculator or scala CliCalculator.scala
 */

import scala.io.StdIn
import scala.util.{Try, Success, Failure}

object CliCalculator extends App {
  println("=== CLI Calculator ===")
  println("Operations: +, -, *, /")
  
  print("Enter first number: ")
  val num1Str = StdIn.readLine()
  val num1Opt = Try(num1Str.toDouble)
  
  if (num1Opt.isFailure) {
    println("Error: Invalid number input")
    System.exit(1)
  }
  
  print("Enter operator (+, -, *, /): ")
  val operator = StdIn.readLine()
  
  print("Enter second number: ")
  val num2Str = StdIn.readLine()
  val num2Opt = Try(num2Str.toDouble)
  
  if (num2Opt.isFailure) {
    println("Error: Invalid number input")
    System.exit(1)
  }
  
  val num1 = num1Opt.get
  val num2 = num2Opt.get
  
  operator match {
    case "+" =>
      val result = num1 + num2
      println(s"Result: $num1 $operator $num2 = $result")
    case "-" =>
      val result = num1 - num2
      println(s"Result: $num1 $operator $num2 = $result")
    case "*" =>
      val result = num1 * num2
      println(s"Result: $num1 $operator $num2 = $result")
    case "/" =>
      if (num2 == 0) {
        println("Error: Cannot divide by zero")
        System.exit(1)
      }
      val result = num1 / num2
      println(s"Result: $num1 $operator $num2 = $result")
    case _ =>
      println("Error: Invalid operator")
      System.exit(1)
  }
}

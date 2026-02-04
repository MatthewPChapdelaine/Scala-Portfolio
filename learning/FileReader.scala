#!/usr/bin/env scala
/*
 * File Reader - Read and display file contents
 * Compile: scalac FileReader.scala
 * Run: scala FileReader <filename> or scala FileReader.scala <filename>
 */

import scala.io.Source
import scala.util.{Try, Success, Failure}
import java.io.{FileNotFoundException, IOException}

object FileReader extends App {
  if (args.length != 1) {
    println("Usage: scala FileReader.scala <filename>")
    System.exit(1)
  }
  
  val filename = args(0)
  
  Try(Source.fromFile(filename)) match {
    case Success(source) =>
      try {
        val contents = source.mkString
        println(s"=== Contents of $filename ===")
        print(contents)
        println(s"\n=== End of file (${contents.length} characters) ===")
      } finally {
        source.close()
      }
    case Failure(e: FileNotFoundException) =>
      println(s"Error: File '$filename' not found")
    case Failure(e: IOException) =>
      println(s"Error reading file: ${e.getMessage}")
    case Failure(e) =>
      println(s"Error: ${e.getMessage}")
  }
}

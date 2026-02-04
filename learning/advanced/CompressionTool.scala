/**
 * CompressionTool.scala
 * 
 * Huffman coding compression and decompression implementation.
 * Command-line tool for compressing and decompressing text data.
 * 
 * Features:
 * - Builds Huffman tree from frequency analysis
 * - Generates optimal prefix codes
 * - Compresses text to binary representation
 * - Decompresses binary back to original text
 * - Calculates compression ratio
 * - File I/O support
 * 
 * Compile: scalac CompressionTool.scala
 * Or use: scala-cli CompressionTool.scala
 * Run: scala CompressionTool compress "Hello World"
 *      scala CompressionTool decompress "compressed_data"
 */

import scala.collection.mutable
import scala.util.{Try, Success, Failure}
import java.io.{File, PrintWriter, FileWriter}
import scala.io.Source

// ============================================================================
// HUFFMAN TREE
// ============================================================================

/** Node in Huffman tree */
sealed trait HuffmanNode {
  def frequency: Int
  def chars: Set[Char]
}

/** Leaf node containing a character */
case class Leaf(char: Char, frequency: Int) extends HuffmanNode {
  override def chars: Set[Char] = Set(char)
}

/** Internal node with left and right children */
case class Internal(left: HuffmanNode, right: HuffmanNode, frequency: Int) extends HuffmanNode {
  override def chars: Set[Char] = left.chars ++ right.chars
}

object HuffmanNode {
  /** Ordering for priority queue (min-heap based on frequency) */
  implicit val ordering: Ordering[HuffmanNode] = Ordering.by[HuffmanNode, Int](_.frequency).reverse
}

// ============================================================================
// HUFFMAN ENCODER/DECODER
// ============================================================================

/**
 * Huffman encoding and decoding implementation.
 * Provides compression and decompression functionality.
 */
class HuffmanCoding {
  
  /**
   * Build frequency map from input text.
   */
  def buildFrequencyMap(text: String): Map[Char, Int] = {
    text.groupBy(identity).view.mapValues(_.length).toMap
  }
  
  /**
   * Build Huffman tree from frequency map.
   */
  def buildHuffmanTree(frequencies: Map[Char, Int]): Option[HuffmanNode] = {
    if (frequencies.isEmpty) return None
    
    // Create initial leaves and add to priority queue
    val pq = mutable.PriorityQueue[HuffmanNode]()(HuffmanNode.ordering)
    frequencies.foreach { case (char, freq) =>
      pq.enqueue(Leaf(char, freq))
    }
    
    // Build tree bottom-up
    while (pq.size > 1) {
      val left = pq.dequeue()
      val right = pq.dequeue()
      val parent = Internal(left, right, left.frequency + right.frequency)
      pq.enqueue(parent)
    }
    
    Some(pq.dequeue())
  }
  
  /**
   * Generate code table from Huffman tree.
   * Returns mapping of character to binary code string.
   */
  def generateCodeTable(root: HuffmanNode): Map[Char, String] = {
    def traverse(node: HuffmanNode, code: String, table: Map[Char, String]): Map[Char, String] = {
      node match {
        case Leaf(char, _) => table + (char -> code)
        case Internal(left, right, _) =>
          val leftTable = traverse(left, code + "0", table)
          traverse(right, code + "1", leftTable)
      }
    }
    
    // Handle single character case
    root match {
      case Leaf(char, _) => Map(char -> "0")
      case _ => traverse(root, "", Map.empty)
    }
  }
  
  /**
   * Encode text using code table.
   */
  def encode(text: String, codeTable: Map[Char, String]): String = {
    text.map(char => codeTable.getOrElse(char, "")).mkString
  }
  
  /**
   * Decode binary string using Huffman tree.
   */
  def decode(encoded: String, root: HuffmanNode): String = {
    if (encoded.isEmpty) return ""
    
    val result = new StringBuilder
    var currentNode = root
    
    for (bit <- encoded) {
      currentNode = currentNode match {
        case Internal(left, right, _) =>
          if (bit == '0') left else right
        case Leaf(char, _) =>
          result.append(char)
          root match {
            case Internal(left, right, _) => if (bit == '0') left else right
            case _ => root
          }
      }
    }
    
    // Handle last character
    currentNode match {
      case Leaf(char, _) => result.append(char)
      case _ => // Incomplete code
    }
    
    result.toString
  }
  
  /**
   * Compress text and return encoded data with metadata.
   */
  def compress(text: String): CompressionResult = {
    if (text.isEmpty) {
      return CompressionResult("", Map.empty, 0, 0, 0.0)
    }
    
    val frequencies = buildFrequencyMap(text)
    val treeOpt = buildHuffmanTree(frequencies)
    
    treeOpt match {
      case Some(tree) =>
        val codeTable = generateCodeTable(tree)
        val encoded = encode(text, codeTable)
        
        val originalBits = text.length * 8 // Assuming 8 bits per char
        val compressedBits = encoded.length
        val ratio = 1.0 - (compressedBits.toDouble / originalBits)
        
        CompressionResult(encoded, codeTable, originalBits, compressedBits, ratio)
        
      case None =>
        CompressionResult("", Map.empty, 0, 0, 0.0)
    }
  }
  
  /**
   * Decompress encoded data using code table.
   */
  def decompress(encoded: String, codeTable: Map[Char, String]): Try[String] = Try {
    // Rebuild frequency map and tree from code table
    val frequencies = codeTable.map { case (char, _) => (char, 1) }.toMap
    buildHuffmanTree(frequencies) match {
      case Some(tree) => decode(encoded, tree)
      case None => throw new Exception("Failed to build Huffman tree")
    }
  }
}

/** Result of compression operation */
case class CompressionResult(
  encoded: String,
  codeTable: Map[Char, String],
  originalBits: Int,
  compressedBits: Int,
  compressionRatio: Double
) {
  def savingsPercent: Double = compressionRatio * 100
  
  override def toString: String = {
    val codeTableStr = codeTable.toList.sortBy(_._1).map { case (char, code) =>
      val displayChar = if (char == ' ') "SPACE" else if (char == '\n') "NEWLINE" else char.toString
      s"  '$displayChar' -> $code"
    }.mkString("\n")
    
    s"""
    |Compression Result:
    |  Original size: $originalBits bits (${originalBits / 8} bytes)
    |  Compressed size: $compressedBits bits (${(compressedBits + 7) / 8} bytes)
    |  Compression ratio: ${f"$compressionRatio%.2f"} (${f"$savingsPercent%.1f"}%% savings)
    |
    |Code Table:
    |$codeTableStr
    |
    |Encoded data: ${encoded.take(100)}${if (encoded.length > 100) "..." else ""}
    """.stripMargin
  }
}

// ============================================================================
// FILE I/O UTILITIES
// ============================================================================

object FileUtils {
  
  def readFile(path: String): Try[String] = Try {
    val source = Source.fromFile(path)
    try source.mkString finally source.close()
  }
  
  def writeFile(path: String, content: String): Try[Unit] = Try {
    val writer = new PrintWriter(new FileWriter(path))
    try writer.write(content) finally writer.close()
  }
  
  def serializeCompression(result: CompressionResult): String = {
    val codeTableStr = result.codeTable.map { case (char, code) =>
      s"${char.toInt}:$code"
    }.mkString(";")
    
    s"${result.encoded}|$codeTableStr"
  }
  
  def deserializeCompression(data: String): Try[(String, Map[Char, String])] = Try {
    val parts = data.split("\\|", 2)
    if (parts.length != 2) throw new Exception("Invalid compression format")
    
    val encoded = parts(0)
    val codeTable = parts(1).split(";").map { entry =>
      val Array(charCode, code) = entry.split(":", 2)
      (charCode.toInt.toChar, code)
    }.toMap
    
    (encoded, codeTable)
  }
}

// ============================================================================
// COMMAND-LINE INTERFACE
// ============================================================================

object CompressionTool {
  
  val huffman = new HuffmanCoding()
  
  def printUsage(): Unit = {
    println("""
    |Huffman Compression Tool
    |========================
    |
    |Usage:
    |  scala CompressionTool compress <text>           - Compress text
    |  scala CompressionTool compress-file <input>     - Compress file
    |  scala CompressionTool decompress <encoded>      - Decompress text
    |  scala CompressionTool decompress-file <input>   - Decompress file
    |  scala CompressionTool demo                      - Run demo
    |  scala CompressionTool benchmark                 - Run benchmarks
    |
    |Examples:
    |  scala CompressionTool compress "Hello, World!"
    |  scala CompressionTool compress-file input.txt
    |  scala CompressionTool demo
    """.stripMargin)
  }
  
  def compressText(text: String): Unit = {
    println(s"Original text: $text")
    println(s"Length: ${text.length} characters\n")
    
    val result = huffman.compress(text)
    println(result)
  }
  
  def compressFile(inputPath: String): Unit = {
    FileUtils.readFile(inputPath) match {
      case Success(text) =>
        println(s"Reading file: $inputPath")
        val result = huffman.compress(text)
        println(result)
        
        // Save compressed data
        val outputPath = inputPath + ".huff"
        val serialized = FileUtils.serializeCompression(result)
        FileUtils.writeFile(outputPath, serialized) match {
          case Success(_) =>
            println(s"\nCompressed data saved to: $outputPath")
          case Failure(ex) =>
            println(s"Error saving file: ${ex.getMessage}")
        }
        
      case Failure(ex) =>
        println(s"Error reading file: ${ex.getMessage}")
    }
  }
  
  def decompressFile(inputPath: String): Unit = {
    FileUtils.readFile(inputPath) match {
      case Success(data) =>
        FileUtils.deserializeCompression(data) match {
          case Success((encoded, codeTable)) =>
            huffman.decompress(encoded, codeTable) match {
              case Success(decompressed) =>
                println(s"Decompressed text:\n$decompressed")
                
                val outputPath = inputPath.replace(".huff", ".txt")
                FileUtils.writeFile(outputPath, decompressed) match {
                  case Success(_) =>
                    println(s"\nDecompressed data saved to: $outputPath")
                  case Failure(ex) =>
                    println(s"Error saving file: ${ex.getMessage}")
                }
                
              case Failure(ex) =>
                println(s"Error decompressing: ${ex.getMessage}")
            }
            
          case Failure(ex) =>
            println(s"Error parsing compressed data: ${ex.getMessage}")
        }
        
      case Failure(ex) =>
        println(s"Error reading file: ${ex.getMessage}")
    }
  }
  
  def runDemo(): Unit = {
    println("=" * 70)
    println("HUFFMAN COMPRESSION DEMO")
    println("=" * 70)
    
    val examples = List(
      ("Short text", "hello"),
      ("Repeated characters", "aaaaaabbbbcccdde"),
      ("English sentence", "The quick brown fox jumps over the lazy dog"),
      ("Lorem ipsum", "Lorem ipsum dolor sit amet, consectetur adipiscing elit"),
      ("Code", "def factorial(n: Int): Int = if (n <= 1) 1 else n * factorial(n - 1)")
    )
    
    examples.foreach { case (name, text) =>
      println(s"\n$name:")
      println("-" * 70)
      val result = huffman.compress(text)
      println(s"Text: $text")
      println(s"Compression: ${f"${result.compressionRatio}%.2f"} (${f"${result.savingsPercent}%.1f"}%% savings)")
      println(s"Original: ${result.originalBits} bits, Compressed: ${result.compressedBits} bits")
      
      // Verify decompression
      huffman.decompress(result.encoded, result.codeTable) match {
        case Success(decompressed) =>
          if (decompressed == text) {
            println("✓ Decompression verified")
          } else {
            println("✗ Decompression mismatch!")
          }
        case Failure(ex) =>
          println(s"✗ Decompression failed: ${ex.getMessage}")
      }
    }
    
    println("\n" + "=" * 70)
  }
  
  def runBenchmark(): Unit = {
    println("=" * 70)
    println("COMPRESSION BENCHMARK")
    println("=" * 70)
    
    // Generate test data of different sizes
    val sizes = List(100, 1000, 10000)
    
    sizes.foreach { size =>
      val text = "abcdefghijklmnopqrstuvwxyz " * (size / 27)
      
      val start = System.nanoTime()
      val result = huffman.compress(text)
      val compressTime = (System.nanoTime() - start) / 1e6
      
      val decompressStart = System.nanoTime()
      huffman.decompress(result.encoded, result.codeTable)
      val decompressTime = (System.nanoTime() - decompressStart) / 1e6
      
      println(f"\nText size: $size characters")
      println(f"  Compression time: $compressTime%.2f ms")
      println(f"  Decompression time: $decompressTime%.2f ms")
      println(f"  Compression ratio: ${result.compressionRatio}%.2f")
      println(f"  Space savings: ${result.savingsPercent}%.1f%%")
    }
    
    println("\n" + "=" * 70)
  }
  
  def main(args: Array[String]): Unit = {
    args.toList match {
      case "compress" :: text :: Nil =>
        compressText(text)
        
      case "compress-file" :: path :: Nil =>
        compressFile(path)
        
      case "decompress-file" :: path :: Nil =>
        decompressFile(path)
        
      case "demo" :: Nil =>
        runDemo()
        
      case "benchmark" :: Nil =>
        runBenchmark()
        
      case _ =>
        printUsage()
    }
  }
}

// ============================================================================
// TESTS
// ============================================================================

object HuffmanTests {
  
  def runTests(): Unit = {
    println("Running Huffman Coding Tests...")
    val huffman = new HuffmanCoding()
    var passed = 0
    var failed = 0
    
    def test(name: String)(body: => Boolean): Unit = {
      print(s"  $name... ")
      try {
        if (body) {
          println("✓")
          passed += 1
        } else {
          println("✗")
          failed += 1
        }
      } catch {
        case ex: Exception =>
          println(s"✗ (${ex.getMessage})")
          failed += 1
      }
    }
    
    test("Empty string") {
      val result = huffman.compress("")
      result.encoded.isEmpty
    }
    
    test("Single character") {
      val result = huffman.compress("a")
      val decompressed = huffman.decompress(result.encoded, result.codeTable)
      decompressed.get == "a"
    }
    
    test("All same character") {
      val text = "aaaaaaa"
      val result = huffman.compress(text)
      val decompressed = huffman.decompress(result.encoded, result.codeTable)
      decompressed.get == text
    }
    
    test("Simple text") {
      val text = "hello world"
      val result = huffman.compress(text)
      val decompressed = huffman.decompress(result.encoded, result.codeTable)
      decompressed.get == text
    }
    
    test("Text with special characters") {
      val text = "Hello, World! 123 @#$"
      val result = huffman.compress(text)
      val decompressed = huffman.decompress(result.encoded, result.codeTable)
      decompressed.get == text
    }
    
    test("Long text") {
      val text = "The quick brown fox jumps over the lazy dog" * 10
      val result = huffman.compress(text)
      val decompressed = huffman.decompress(result.encoded, result.codeTable)
      decompressed.get == text && result.compressionRatio > 0
    }
    
    println(s"\nTests: $passed passed, $failed failed")
  }
}

// Main entry point
object CompressionToolApp extends App {
  if (args.isEmpty || args.head == "demo") {
    CompressionTool.runDemo()
    println("\nRunning tests...")
    HuffmanTests.runTests()
  } else {
    CompressionTool.main(args)
  }
}

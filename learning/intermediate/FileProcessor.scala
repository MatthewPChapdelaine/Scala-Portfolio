// File Processor - Process CSV/text files and calculate statistics
//
// Run: scala FileProcessor.scala

import scala.io.Source
import java.io.PrintWriter

case class Stats(
  count: Int,
  sum: Double,
  mean: Double,
  median: Double,
  min: Double,
  max: Double,
  stdDev: Double
)

object FileProcessor {
  def calculateStats(values: List[Double]): Option[Stats] = {
    if (values.isEmpty) return None
    
    val sorted = values.sorted
    val n = values.length
    val sum = values.sum
    val mean = sum / n
    
    val median = if (n % 2 == 0) {
      (sorted(n / 2 - 1) + sorted(n / 2)) / 2
    } else {
      sorted(n / 2)
    }
    
    val variance = values.map(v => math.pow(v - mean, 2)).sum / n
    val stdDev = math.sqrt(variance)
    
    Some(Stats(n, sum, mean, median, sorted.min, sorted.max, stdDev))
  }
  
  def generateReport(title: String, stats: Option[Stats]): String = {
    val line = "=" * 50
    val sb = new StringBuilder()
    sb.append(s"\n$line\n")
    sb.append(s"${" " * ((50 - title.length) / 2)}$title\n")
    sb.append(s"$line\n\n")
    
    stats match {
      case None => sb.append("No data available\n")
      case Some(s) =>
        sb.append(f"  Count:              ${s.count}%d\n")
        sb.append(f"  Sum:                ${s.sum}%.2f\n")
        sb.append(f"  Mean:               ${s.mean}%.2f\n")
        sb.append(f"  Median:             ${s.median}%.2f\n")
        sb.append(f"  Min:                ${s.min}%.2f\n")
        sb.append(f"  Max:                ${s.max}%.2f\n")
        sb.append(f"  Standard Deviation: ${s.stdDev}%.2f\n")
    }
    
    sb.append(s"\n$line\n")
    sb.toString
  }
  
  def main(args: Array[String]): Unit = {
    println("=== File Processor Demo ===\n")
    
    // Sample data
    val salesData = List(
      Map("date" -> "2024-01-01", "product" -> "Widget", "quantity" -> "5", "total" -> "99.95"),
      Map("date" -> "2024-01-02", "product" -> "Gadget", "quantity" -> "3", "total" -> "89.97"),
      Map("date" -> "2024-01-03", "product" -> "Widget", "quantity" -> "8", "total" -> "159.92")
    )
    
    println(s"Processing ${salesData.length} records\n")
    
    // Calculate statistics
    val quantities = salesData.flatMap(_("quantity").toDoubleOption)
    val qStats = calculateStats(quantities)
    print(generateReport("Quantity Statistics", qStats))
    
    val totals = salesData.flatMap(_("total").toDoubleOption)
    val tStats = calculateStats(totals)
    print(generateReport("Sales Total Statistics", tStats))
    
    println("\n✓ Processing demo complete")
  }
}

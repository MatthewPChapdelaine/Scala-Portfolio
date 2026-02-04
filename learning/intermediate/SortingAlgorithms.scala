// Sorting Algorithms - QuickSort, MergeSort, BubbleSort
//
// Run: scala SortingAlgorithms.scala

object SortingAlgorithms {
  def quickSort(arr: List[Int]): List[Int] = arr match {
    case Nil => Nil
    case pivot :: rest =>
      val (left, right) = rest.partition(_ < pivot)
      quickSort(left) ++ List(pivot) ++ quickSort(right)
  }
  
  def mergeSort(arr: List[Int]): List[Int] = {
    def merge(left: List[Int], right: List[Int]): List[Int] = (left, right) match {
      case (Nil, r) => r
      case (l, Nil) => l
      case (l :: ls, r :: rs) =>
        if (l <= r) l :: merge(ls, right)
        else r :: merge(left, rs)
    }
    
    val n = arr.length / 2
    if (n == 0) arr
    else {
      val (left, right) = arr.splitAt(n)
      merge(mergeSort(left), mergeSort(right))
    }
  }
  
  def bubbleSort(arr: List[Int]): List[Int] = {
    def bubble(arr: Array[Int]): Array[Int] = {
      for (i <- 0 until arr.length - 1) {
        var swapped = false
        for (j <- 0 until arr.length - i - 1) {
          if (arr(j) > arr(j + 1)) {
            val temp = arr(j)
            arr(j) = arr(j + 1)
            arr(j + 1) = temp
            swapped = true
          }
        }
        if (!swapped) return arr
      }
      arr
    }
    bubble(arr.toArray).toList
  }
  
  def isSorted(arr: List[Int]): Boolean = {
    arr.sliding(2).forall { case List(a, b) => a <= b; case _ => true }
  }
  
  def main(args: Array[String]): Unit = {
    println("=== Sorting Algorithms Demo ===\n")
    
    val small = List(64, 34, 25, 12, 22, 11, 90)
    println("1. Small Array Test:")
    println(s"   Original: ${small.mkString(", ")}")
    println(s"   QuickSort: ${quickSort(small).mkString(", ")}")
    println(s"   MergeSort: ${mergeSort(small).mkString(", ")}")
    println(s"   BubbleSort: ${bubbleSort(small).mkString(", ")}")
    
    println("\n✓ Sorting demo complete")
  }
}

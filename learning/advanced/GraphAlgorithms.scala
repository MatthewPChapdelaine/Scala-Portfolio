/**
 * GraphAlgorithms.scala
 * 
 * Comprehensive graph algorithms implementation using immutable collections.
 * Demonstrates functional programming approach to classic graph problems.
 * 
 * Algorithms implemented:
 * 1. Breadth-First Search (BFS)
 * 2. Depth-First Search (DFS)
 * 3. Dijkstra's Shortest Path
 * 4. Topological Sort
 * 5. Cycle Detection
 * 6. Connected Components
 * 7. Minimum Spanning Tree (Kruskal's)
 * 
 * Compile: scalac GraphAlgorithms.scala
 * Or use: scala-cli GraphAlgorithms.scala
 * Run: scala GraphAlgorithms
 */

import scala.collection.{immutable, mutable}
import scala.annotation.tailrec
import scala.util.{Try, Success, Failure}

// ============================================================================
// GRAPH REPRESENTATIONS
// ============================================================================

/** Edge in a weighted graph */
case class Edge[V](from: V, to: V, weight: Double = 1.0) {
  def reverse: Edge[V] = Edge(to, from, weight)
}

/** Graph trait - immutable by default */
sealed trait Graph[V] {
  def vertices: Set[V]
  def edges: Set[Edge[V]]
  def neighbors(v: V): Set[V]
  def addVertex(v: V): Graph[V]
  def addEdge(edge: Edge[V]): Graph[V]
  def getWeight(from: V, to: V): Option[Double]
}

/** Directed graph implementation using adjacency list */
case class DirectedGraph[V](
  adjacencyList: Map[V, Set[(V, Double)]] = Map.empty[V, Set[(V, Double)]]
) extends Graph[V] {
  
  override def vertices: Set[V] = adjacencyList.keySet
  
  override def edges: Set[Edge[V]] = {
    adjacencyList.flatMap { case (from, neighbors) =>
      neighbors.map { case (to, weight) => Edge(from, to, weight) }
    }.toSet
  }
  
  override def neighbors(v: V): Set[V] = 
    adjacencyList.getOrElse(v, Set.empty).map(_._1)
  
  override def addVertex(v: V): DirectedGraph[V] = {
    if (adjacencyList.contains(v)) this
    else copy(adjacencyList = adjacencyList + (v -> Set.empty))
  }
  
  override def addEdge(edge: Edge[V]): DirectedGraph[V] = {
    val withVertices = addVertex(edge.from).addVertex(edge.to)
    val currentNeighbors = withVertices.adjacencyList(edge.from)
    val newNeighbors = currentNeighbors + ((edge.to, edge.weight))
    withVertices.copy(adjacencyList = withVertices.adjacencyList + (edge.from -> newNeighbors))
  }
  
  override def getWeight(from: V, to: V): Option[Double] = {
    adjacencyList.get(from).flatMap { neighbors =>
      neighbors.find(_._1 == to).map(_._2)
    }
  }
  
  def transpose: DirectedGraph[V] = {
    val reversedEdges = edges.map(_.reverse)
    reversedEdges.foldLeft(DirectedGraph[V]())((g, e) => g.addEdge(e))
  }
}

/** Undirected graph - edges work both ways */
case class UndirectedGraph[V](
  adjacencyList: Map[V, Set[(V, Double)]] = Map.empty[V, Set[(V, Double)]]
) extends Graph[V] {
  
  override def vertices: Set[V] = adjacencyList.keySet
  
  override def edges: Set[Edge[V]] = {
    adjacencyList.flatMap { case (from, neighbors) =>
      neighbors.filter(n => from.hashCode() <= n._1.hashCode()).map { case (to, weight) => 
        Edge(from, to, weight) 
      }
    }.toSet
  }
  
  override def neighbors(v: V): Set[V] = 
    adjacencyList.getOrElse(v, Set.empty).map(_._1)
  
  override def addVertex(v: V): UndirectedGraph[V] = {
    if (adjacencyList.contains(v)) this
    else copy(adjacencyList = adjacencyList + (v -> Set.empty))
  }
  
  override def addEdge(edge: Edge[V]): UndirectedGraph[V] = {
    val withVertices = addVertex(edge.from).addVertex(edge.to)
    
    val fromNeighbors = withVertices.adjacencyList(edge.from) + ((edge.to, edge.weight))
    val toNeighbors = withVertices.adjacencyList(edge.to) + ((edge.from, edge.weight))
    
    withVertices.copy(adjacencyList = 
      withVertices.adjacencyList + (edge.from -> fromNeighbors) + (edge.to -> toNeighbors)
    )
  }
  
  override def getWeight(from: V, to: V): Option[Double] = {
    adjacencyList.get(from).flatMap { neighbors =>
      neighbors.find(_._1 == to).map(_._2)
    }
  }
}

// ============================================================================
// GRAPH ALGORITHMS
// ============================================================================

object GraphAlgorithms {
  
  // ==========================================================================
  // BREADTH-FIRST SEARCH (BFS)
  // ==========================================================================
  
  /**
   * BFS traversal - visits all reachable vertices level by level.
   * Returns vertices in BFS order.
   */
  def bfs[V](graph: Graph[V], start: V): List[V] = {
    @tailrec
    def bfsHelper(queue: List[V], visited: Set[V], result: List[V]): List[V] = {
      queue match {
        case Nil => result.reverse
        case head :: tail =>
          if (visited.contains(head)) {
            bfsHelper(tail, visited, result)
          } else {
            val neighbors = graph.neighbors(head).filterNot(visited.contains).toList
            bfsHelper(tail ++ neighbors, visited + head, head :: result)
          }
      }
    }
    
    if (!graph.vertices.contains(start)) List.empty
    else bfsHelper(List(start), Set.empty, List.empty)
  }
  
  /**
   * BFS shortest path - finds shortest path (unweighted).
   */
  def bfsShortestPath[V](graph: Graph[V], start: V, end: V): Option[List[V]] = {
    @tailrec
    def search(queue: List[(V, List[V])], visited: Set[V]): Option[List[V]] = {
      queue match {
        case Nil => None
        case (current, path) :: tail =>
          if (current == end) Some((path :+ current).reverse)
          else if (visited.contains(current)) search(tail, visited)
          else {
            val neighbors = graph.neighbors(current)
              .filterNot(visited.contains)
              .map(n => (n, current :: path))
              .toList
            search(tail ++ neighbors, visited + current)
          }
      }
    }
    
    if (!graph.vertices.contains(start) || !graph.vertices.contains(end)) None
    else search(List((start, List.empty)), Set.empty)
  }
  
  // ==========================================================================
  // DEPTH-FIRST SEARCH (DFS)
  // ==========================================================================
  
  /**
   * DFS traversal - visits all reachable vertices depth-first.
   */
  def dfs[V](graph: Graph[V], start: V): List[V] = {
    def dfsHelper(current: V, visited: Set[V]): (Set[V], List[V]) = {
      if (visited.contains(current)) {
        (visited, List.empty)
      } else {
        val newVisited = visited + current
        val (finalVisited, childResults) = graph.neighbors(current)
          .foldLeft((newVisited, List.empty[V])) { case ((vis, res), neighbor) =>
            val (newVis, newRes) = dfsHelper(neighbor, vis)
            (newVis, res ++ newRes)
          }
        (finalVisited, current :: childResults)
      }
    }
    
    if (!graph.vertices.contains(start)) List.empty
    else dfsHelper(start, Set.empty)._2
  }
  
  /**
   * DFS with explicit stack (iterative version).
   */
  def dfsIterative[V](graph: Graph[V], start: V): List[V] = {
    @tailrec
    def search(stack: List[V], visited: Set[V], result: List[V]): List[V] = {
      stack match {
        case Nil => result.reverse
        case head :: tail =>
          if (visited.contains(head)) {
            search(tail, visited, result)
          } else {
            val neighbors = graph.neighbors(head).filterNot(visited.contains).toList
            search(neighbors ++ tail, visited + head, head :: result)
          }
      }
    }
    
    if (!graph.vertices.contains(start)) List.empty
    else search(List(start), Set.empty, List.empty)
  }
  
  // ==========================================================================
  // DIJKSTRA'S SHORTEST PATH
  // ==========================================================================
  
  /**
   * Dijkstra's algorithm - finds shortest path in weighted graph.
   * Returns distances map and predecessors map.
   */
  def dijkstra[V](graph: Graph[V], start: V): (Map[V, Double], Map[V, V]) = {
    val distances = mutable.Map[V, Double](start -> 0.0).withDefaultValue(Double.PositiveInfinity)
    val predecessors = mutable.Map[V, V]()
    val pq = mutable.PriorityQueue[(V, Double)]()(Ordering.by(-_._2))
    val visited = mutable.Set[V]()
    
    pq.enqueue((start, 0.0))
    
    while (pq.nonEmpty) {
      val (current, currentDist) = pq.dequeue()
      
      if (!visited.contains(current)) {
        visited += current
        
        graph.neighbors(current).foreach { neighbor =>
          val weight = graph.getWeight(current, neighbor).getOrElse(1.0)
          val newDist = currentDist + weight
          
          if (newDist < distances(neighbor)) {
            distances(neighbor) = newDist
            predecessors(neighbor) = current
            pq.enqueue((neighbor, newDist))
          }
        }
      }
    }
    
    (distances.toMap, predecessors.toMap)
  }
  
  /**
   * Extract path from predecessors map.
   */
  def extractPath[V](predecessors: Map[V, V], start: V, end: V): Option[List[V]] = {
    @tailrec
    def buildPath(current: V, path: List[V]): Option[List[V]] = {
      if (current == start) {
        Some(current :: path)
      } else {
        predecessors.get(current) match {
          case Some(pred) => buildPath(pred, current :: path)
          case None => None
        }
      }
    }
    
    if (!predecessors.contains(end) && start != end) None
    else buildPath(end, List.empty)
  }
  
  // ==========================================================================
  // TOPOLOGICAL SORT
  // ==========================================================================
  
  /**
   * Topological sort using DFS - orders vertices in dependency order.
   * Returns None if graph has a cycle.
   */
  def topologicalSort[V](graph: DirectedGraph[V]): Option[List[V]] = {
    val visited = mutable.Set[V]()
    val recursionStack = mutable.Set[V]()
    val result = mutable.ListBuffer[V]()
    var hasCycle = false
    
    def visit(v: V): Unit = {
      if (hasCycle) return
      
      if (recursionStack.contains(v)) {
        hasCycle = true
        return
      }
      
      if (!visited.contains(v)) {
        visited += v
        recursionStack += v
        
        graph.neighbors(v).foreach(visit)
        
        recursionStack -= v
        result.prepend(v)
      }
    }
    
    graph.vertices.foreach { v =>
      if (!visited.contains(v)) visit(v)
    }
    
    if (hasCycle) None else Some(result.toList)
  }
  
  /**
   * Kahn's algorithm for topological sort (BFS-based).
   */
  def topologicalSortKahn[V](graph: DirectedGraph[V]): Option[List[V]] = {
    val inDegree = mutable.Map[V, Int]().withDefaultValue(0)
    
    // Calculate in-degrees
    graph.vertices.foreach { v =>
      inDegree(v) = 0
    }
    graph.edges.foreach { edge =>
      inDegree(edge.to) += 1
    }
    
    // Start with vertices having no incoming edges
    val queue = mutable.Queue[V]()
    inDegree.filter(_._2 == 0).keys.foreach(queue.enqueue(_))
    
    val result = mutable.ListBuffer[V]()
    
    while (queue.nonEmpty) {
      val v = queue.dequeue()
      result += v
      
      graph.neighbors(v).foreach { neighbor =>
        inDegree(neighbor) -= 1
        if (inDegree(neighbor) == 0) {
          queue.enqueue(neighbor)
        }
      }
    }
    
    if (result.length == graph.vertices.size) Some(result.toList)
    else None // Cycle detected
  }
  
  // ==========================================================================
  // CYCLE DETECTION
  // ==========================================================================
  
  /**
   * Detect cycle in directed graph using DFS.
   */
  def hasCycleDirected[V](graph: DirectedGraph[V]): Boolean = {
    val visited = mutable.Set[V]()
    val recursionStack = mutable.Set[V]()
    
    def dfsCheck(v: V): Boolean = {
      visited += v
      recursionStack += v
      
      val hasCycle = graph.neighbors(v).exists { neighbor =>
        if (!visited.contains(neighbor)) {
          dfsCheck(neighbor)
        } else {
          recursionStack.contains(neighbor)
        }
      }
      
      recursionStack -= v
      hasCycle
    }
    
    graph.vertices.exists(v => !visited.contains(v) && dfsCheck(v))
  }
  
  /**
   * Detect cycle in undirected graph using DFS.
   */
  def hasCycleUndirected[V](graph: UndirectedGraph[V]): Boolean = {
    val visited = mutable.Set[V]()
    
    def dfsCheck(v: V, parent: Option[V]): Boolean = {
      visited += v
      
      graph.neighbors(v).exists { neighbor =>
        if (!visited.contains(neighbor)) {
          dfsCheck(neighbor, Some(v))
        } else {
          parent.forall(_ != neighbor)
        }
      }
    }
    
    graph.vertices.exists(v => !visited.contains(v) && dfsCheck(v, None))
  }
  
  // ==========================================================================
  // CONNECTED COMPONENTS
  // ==========================================================================
  
  /**
   * Find all connected components in undirected graph.
   */
  def connectedComponents[V](graph: UndirectedGraph[V]): List[Set[V]] = {
    val visited = mutable.Set[V]()
    val components = mutable.ListBuffer[Set[V]]()
    
    def exploreComponent(start: V): Set[V] = {
      val component = mutable.Set[V]()
      val queue = mutable.Queue[V](start)
      
      while (queue.nonEmpty) {
        val v = queue.dequeue()
        if (!visited.contains(v)) {
          visited += v
          component += v
          graph.neighbors(v).filterNot(visited.contains).foreach(queue.enqueue(_))
        }
      }
      
      component.toSet
    }
    
    graph.vertices.foreach { v =>
      if (!visited.contains(v)) {
        components += exploreComponent(v)
      }
    }
    
    components.toList
  }
  
  /**
   * Find strongly connected components in directed graph (Kosaraju's algorithm).
   */
  def stronglyConnectedComponents[V](graph: DirectedGraph[V]): List[Set[V]] = {
    val visited = mutable.Set[V]()
    val finishStack = mutable.Stack[V]()
    
    // First DFS to fill stack with finish times
    def dfs1(v: V): Unit = {
      visited += v
      graph.neighbors(v).filterNot(visited.contains).foreach(dfs1)
      finishStack.push(v)
    }
    
    graph.vertices.foreach(v => if (!visited.contains(v)) dfs1(v))
    
    // Second DFS on transposed graph
    val transposed = graph.transpose
    visited.clear()
    val components = mutable.ListBuffer[Set[V]]()
    
    def dfs2(v: V, component: mutable.Set[V]): Unit = {
      visited += v
      component += v
      transposed.neighbors(v).filterNot(visited.contains).foreach(dfs2(_, component))
    }
    
    while (finishStack.nonEmpty) {
      val v = finishStack.pop()
      if (!visited.contains(v)) {
        val component = mutable.Set[V]()
        dfs2(v, component)
        components += component.toSet
      }
    }
    
    components.toList
  }
  
  // ==========================================================================
  // MINIMUM SPANNING TREE (Kruskal's Algorithm)
  // ==========================================================================
  
  /**
   * Find minimum spanning tree using Kruskal's algorithm with Union-Find.
   */
  def minimumSpanningTree[V](graph: UndirectedGraph[V]): (List[Edge[V]], Double) = {
    // Union-Find data structure
    class UnionFind {
      private val parent = mutable.Map[V, V]()
      private val rank = mutable.Map[V, Int]()
      
      graph.vertices.foreach { v =>
        parent(v) = v
        rank(v) = 0
      }
      
      @tailrec
      final def find(v: V): V = {
        if (parent(v) == v) v
        else {
          parent(v) = parent(parent(v)) // Path compression
          find(parent(v))
        }
      }
      
      def union(v1: V, v2: V): Boolean = {
        val root1 = find(v1)
        val root2 = find(v2)
        
        if (root1 == root2) false
        else {
          // Union by rank
          if (rank(root1) < rank(root2)) {
            parent(root1) = root2
          } else if (rank(root1) > rank(root2)) {
            parent(root2) = root1
          } else {
            parent(root2) = root1
            rank(root1) += 1
          }
          true
        }
      }
    }
    
    val uf = new UnionFind()
    val sortedEdges = graph.edges.toList.sortBy(_.weight)
    val mstEdges = mutable.ListBuffer[Edge[V]]()
    var totalWeight = 0.0
    
    sortedEdges.foreach { edge =>
      if (uf.union(edge.from, edge.to)) {
        mstEdges += edge
        totalWeight += edge.weight
      }
    }
    
    (mstEdges.toList, totalWeight)
  }
}

// ============================================================================
// DEMO AND TESTING
// ============================================================================

object GraphAlgorithmsDemo extends App {
  
  import GraphAlgorithms._
  
  println("=" * 70)
  println("GRAPH ALGORITHMS DEMO")
  println("=" * 70)
  
  // ==========================================================================
  // 1. BFS and DFS
  // ==========================================================================
  
  println("\n1. BFS and DFS on Undirected Graph")
  println("-" * 70)
  
  val undirected = UndirectedGraph[String]()
    .addEdge(Edge("A", "B"))
    .addEdge(Edge("A", "C"))
    .addEdge(Edge("B", "D"))
    .addEdge(Edge("C", "D"))
    .addEdge(Edge("D", "E"))
  
  println(s"Vertices: ${undirected.vertices.mkString(", ")}")
  println(s"Edges: ${undirected.edges.size}")
  
  val bfsResult = bfs(undirected, "A")
  println(s"\nBFS from A: ${bfsResult.mkString(" -> ")}")
  
  val dfsResult = dfs(undirected, "A")
  println(s"DFS from A: ${dfsResult.mkString(" -> ")}")
  
  val path = bfsShortestPath(undirected, "A", "E")
  println(s"Shortest path A to E: ${path.map(_.mkString(" -> ")).getOrElse("Not found")}")
  
  // ==========================================================================
  // 2. Dijkstra's Algorithm
  // ==========================================================================
  
  println("\n2. Dijkstra's Shortest Path (Weighted Graph)")
  println("-" * 70)
  
  val weighted = DirectedGraph[String]()
    .addEdge(Edge("A", "B", 4.0))
    .addEdge(Edge("A", "C", 2.0))
    .addEdge(Edge("B", "C", 1.0))
    .addEdge(Edge("B", "D", 5.0))
    .addEdge(Edge("C", "D", 8.0))
    .addEdge(Edge("C", "E", 10.0))
    .addEdge(Edge("D", "E", 2.0))
    .addEdge(Edge("D", "F", 6.0))
    .addEdge(Edge("E", "F", 3.0))
  
  val (distances, predecessors) = dijkstra(weighted, "A")
  
  println("Shortest distances from A:")
  distances.toList.sortBy(_._1).foreach { case (v, d) =>
    val pathOpt = extractPath(predecessors, "A", v)
    val pathStr = pathOpt.map(_.mkString(" -> ")).getOrElse("unreachable")
    println(s"  $v: $d (path: $pathStr)")
  }
  
  // ==========================================================================
  // 3. Topological Sort
  // ==========================================================================
  
  println("\n3. Topological Sort (DAG)")
  println("-" * 70)
  
  val dag = DirectedGraph[String]()
    .addEdge(Edge("shirt", "tie"))
    .addEdge(Edge("shirt", "belt"))
    .addEdge(Edge("tie", "jacket"))
    .addEdge(Edge("belt", "jacket"))
    .addEdge(Edge("pants", "belt"))
    .addEdge(Edge("pants", "shoes"))
    .addEdge(Edge("socks", "shoes"))
    .addEdge(Edge("underwear", "pants"))
    .addEdge(Edge("underwear", "shoes"))
  
  topologicalSort(dag) match {
    case Some(order) =>
      println(s"Dressing order: ${order.mkString(" -> ")}")
    case None =>
      println("Graph has a cycle!")
  }
  
  topologicalSortKahn(dag) match {
    case Some(order) =>
      println(s"Kahn's algorithm: ${order.mkString(" -> ")}")
    case None =>
      println("Graph has a cycle!")
  }
  
  // ==========================================================================
  // 4. Cycle Detection
  // ==========================================================================
  
  println("\n4. Cycle Detection")
  println("-" * 70)
  
  val cyclicDirected = DirectedGraph[Int]()
    .addEdge(Edge(1, 2))
    .addEdge(Edge(2, 3))
    .addEdge(Edge(3, 4))
    .addEdge(Edge(4, 2)) // Creates cycle: 2 -> 3 -> 4 -> 2
  
  println(s"Directed graph has cycle: ${hasCycleDirected(cyclicDirected)}")
  
  val acyclicDirected = DirectedGraph[Int]()
    .addEdge(Edge(1, 2))
    .addEdge(Edge(2, 3))
    .addEdge(Edge(3, 4))
  
  println(s"Acyclic directed graph has cycle: ${hasCycleDirected(acyclicDirected)}")
  
  val cyclicUndirected = UndirectedGraph[Int]()
    .addEdge(Edge(1, 2))
    .addEdge(Edge(2, 3))
    .addEdge(Edge(3, 1)) // Creates cycle
  
  println(s"Undirected graph has cycle: ${hasCycleUndirected(cyclicUndirected)}")
  
  // ==========================================================================
  // 5. Connected Components
  // ==========================================================================
  
  println("\n5. Connected Components")
  println("-" * 70)
  
  val disconnected = UndirectedGraph[Int]()
    .addEdge(Edge(1, 2))
    .addEdge(Edge(2, 3))
    .addEdge(Edge(4, 5))
    .addEdge(Edge(6, 7))
    .addEdge(Edge(7, 8))
  
  val components = connectedComponents(disconnected)
  println(s"Found ${components.length} connected components:")
  components.zipWithIndex.foreach { case (comp, idx) =>
    println(s"  Component ${idx + 1}: {${comp.toList.sorted.mkString(", ")}}")
  }
  
  // Strongly connected components
  val directed = DirectedGraph[Int]()
    .addEdge(Edge(1, 2))
    .addEdge(Edge(2, 3))
    .addEdge(Edge(3, 1))
    .addEdge(Edge(3, 4))
    .addEdge(Edge(4, 5))
    .addEdge(Edge(5, 6))
    .addEdge(Edge(6, 4))
  
  val sccs = stronglyConnectedComponents(directed)
  println(s"\nFound ${sccs.length} strongly connected components:")
  sccs.zipWithIndex.foreach { case (comp, idx) =>
    println(s"  SCC ${idx + 1}: {${comp.toList.sorted.mkString(", ")}}")
  }
  
  // ==========================================================================
  // 6. Minimum Spanning Tree
  // ==========================================================================
  
  println("\n6. Minimum Spanning Tree (Kruskal's Algorithm)")
  println("-" * 70)
  
  val weightedUndirected = UndirectedGraph[String]()
    .addEdge(Edge("A", "B", 7.0))
    .addEdge(Edge("A", "D", 5.0))
    .addEdge(Edge("B", "C", 8.0))
    .addEdge(Edge("B", "D", 9.0))
    .addEdge(Edge("B", "E", 7.0))
    .addEdge(Edge("C", "E", 5.0))
    .addEdge(Edge("D", "E", 15.0))
    .addEdge(Edge("D", "F", 6.0))
    .addEdge(Edge("E", "F", 8.0))
    .addEdge(Edge("E", "G", 9.0))
    .addEdge(Edge("F", "G", 11.0))
  
  val (mstEdges, totalWeight) = minimumSpanningTree(weightedUndirected)
  println(s"MST Total Weight: $totalWeight")
  println("MST Edges:")
  mstEdges.sortBy(_.weight).foreach { edge =>
    println(s"  ${edge.from} -- ${edge.to} (weight: ${edge.weight})")
  }
  
  println("\n" + "=" * 70)
  println("All graph algorithms demonstrated successfully!")
  println("=" * 70)
}

// Run the demo
object GraphAlgorithms extends App {
  GraphAlgorithmsDemo.main(Array.empty)
}

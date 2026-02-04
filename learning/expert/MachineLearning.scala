/**
 * MachineLearning.scala
 * Machine learning algorithms implemented from scratch in functional Scala.
 * 
 * Includes:
 * - Linear Regression with gradient descent
 * - Logistic Regression for classification
 * - Neural Network with backpropagation
 * - K-Means clustering
 * 
 * Compile: scalac MachineLearning.scala
 * Run: scala MachineLearning
 */

import scala.util.Random
import scala.math._

// Vector and Matrix operations
object LinearAlgebra {
  type Vector = Array[Double]
  type Matrix = Array[Array[Double]]
  
  def dot(v1: Vector, v2: Vector): Double = 
    v1.zip(v2).map { case (a, b) => a * b }.sum
  
  def add(v1: Vector, v2: Vector): Vector = 
    v1.zip(v2).map { case (a, b) => a + b }
  
  def subtract(v1: Vector, v2: Vector): Vector = 
    v1.zip(v2).map { case (a, b) => a - b }
  
  def scale(v: Vector, scalar: Double): Vector = 
    v.map(_ * scalar)
  
  def norm(v: Vector): Double = 
    sqrt(v.map(x => x * x).sum)
  
  def distance(v1: Vector, v2: Vector): Double = 
    norm(subtract(v1, v2))
  
  def matmul(m: Matrix, v: Vector): Vector = 
    m.map(row => dot(row, v))
  
  def transpose(m: Matrix): Matrix = 
    if (m.isEmpty) Array.empty
    else m.head.indices.map(i => m.map(_(i))).toArray
  
  def outerProduct(v1: Vector, v2: Vector): Matrix = 
    v1.map(a => v2.map(b => a * b))
}

import LinearAlgebra._

/**
 * Linear Regression with Gradient Descent
 */
case class LinearRegression(learningRate: Double = 0.01, iterations: Int = 1000) {
  
  def fit(X: Matrix, y: Vector): LinearRegressionModel = {
    val n = X.length
    val m = X.head.length
    
    var weights = Array.fill(m)(0.0)
    var bias = 0.0
    
    for (_ <- 0 until iterations) {
      val predictions = X.map(x => dot(x, weights) + bias)
      val errors = predictions.zip(y).map { case (pred, actual) => pred - actual }
      
      // Compute gradients
      val weightGradients = X.head.indices.map { j =>
        errors.zip(X).map { case (err, xi) => err * xi(j) }.sum / n
      }.toArray
      
      val biasGradient = errors.sum / n
      
      // Update parameters
      weights = subtract(weights, scale(weightGradients, learningRate))
      bias -= learningRate * biasGradient
    }
    
    LinearRegressionModel(weights, bias)
  }
}

case class LinearRegressionModel(weights: Vector, bias: Double) {
  def predict(x: Vector): Double = dot(x, weights) + bias
  def predict(X: Matrix): Vector = X.map(predict)
  
  def score(X: Matrix, y: Vector): Double = {
    val predictions = predict(X)
    val meanY = y.sum / y.length
    val ssRes = predictions.zip(y).map { case (pred, actual) => 
      pow(actual - pred, 2) 
    }.sum
    val ssTot = y.map(yi => pow(yi - meanY, 2)).sum
    1 - (ssRes / ssTot) // R² score
  }
}

/**
 * Logistic Regression for Binary Classification
 */
case class LogisticRegression(learningRate: Double = 0.01, iterations: Int = 1000) {
  
  private def sigmoid(z: Double): Double = 1.0 / (1.0 + exp(-z))
  
  def fit(X: Matrix, y: Vector): LogisticRegressionModel = {
    val n = X.length
    val m = X.head.length
    
    var weights = Array.fill(m)(0.0)
    var bias = 0.0
    
    for (_ <- 0 until iterations) {
      val predictions = X.map(x => sigmoid(dot(x, weights) + bias))
      val errors = predictions.zip(y).map { case (pred, actual) => pred - actual }
      
      // Compute gradients
      val weightGradients = X.head.indices.map { j =>
        errors.zip(X).map { case (err, xi) => err * xi(j) }.sum / n
      }.toArray
      
      val biasGradient = errors.sum / n
      
      // Update parameters
      weights = subtract(weights, scale(weightGradients, learningRate))
      bias -= learningRate * biasGradient
    }
    
    LogisticRegressionModel(weights, bias)
  }
}

case class LogisticRegressionModel(weights: Vector, bias: Double) {
  private def sigmoid(z: Double): Double = 1.0 / (1.0 + exp(-z))
  
  def predictProba(x: Vector): Double = sigmoid(dot(x, weights) + bias)
  def predict(x: Vector): Int = if (predictProba(x) >= 0.5) 1 else 0
  def predict(X: Matrix): Vector = X.map(x => predict(x).toDouble)
  
  def accuracy(X: Matrix, y: Vector): Double = {
    val predictions = predict(X)
    predictions.zip(y).count { case (pred, actual) => pred == actual }.toDouble / y.length
  }
}

/**
 * Neural Network with Backpropagation
 */
case class NeuralNetwork(
  inputSize: Int,
  hiddenSize: Int,
  outputSize: Int,
  learningRate: Double = 0.1,
  epochs: Int = 100
) {
  
  private val random = new Random(42)
  
  private def sigmoid(z: Double): Double = 1.0 / (1.0 + exp(-z))
  private def sigmoidDerivative(z: Double): Double = {
    val s = sigmoid(z)
    s * (1 - s)
  }
  
  private def initializeWeights(rows: Int, cols: Int): Matrix = 
    Array.fill(rows, cols)(random.nextGaussian() * 0.5)
  
  def train(X: Matrix, y: Matrix): NeuralNetworkModel = {
    var weightsInputHidden = initializeWeights(inputSize, hiddenSize)
    var weightsHiddenOutput = initializeWeights(hiddenSize, outputSize)
    var biasHidden = Array.fill(hiddenSize)(0.0)
    var biasOutput = Array.fill(outputSize)(0.0)
    
    for (epoch <- 0 until epochs) {
      var totalLoss = 0.0
      
      for (i <- X.indices) {
        val input = X(i)
        val target = y(i)
        
        // Forward pass
        val hiddenInput = (0 until hiddenSize).map { j =>
          input.indices.map(k => input(k) * weightsInputHidden(k)(j)).sum + biasHidden(j)
        }.toArray
        val hiddenOutput = hiddenInput.map(sigmoid)
        
        val outputInput = (0 until outputSize).map { j =>
          hiddenOutput.indices.map(k => hiddenOutput(k) * weightsHiddenOutput(k)(j)).sum + biasOutput(j)
        }.toArray
        val output = outputInput.map(sigmoid)
        
        // Compute loss
        totalLoss += output.zip(target).map { case (o, t) => pow(o - t, 2) }.sum
        
        // Backward pass
        val outputError = output.indices.map { idx =>
          (output(idx) - target(idx)) * sigmoidDerivative(outputInput(idx))
        }.toArray
        val hiddenError = hiddenOutput.indices.map { j =>
          outputError.indices.map(k => outputError(k) * weightsHiddenOutput(j)(k)).sum * 
            sigmoidDerivative(hiddenInput(j))
        }.toArray
        
        // Update weights and biases
        for (j <- weightsHiddenOutput.indices; k <- weightsHiddenOutput(j).indices) {
          weightsHiddenOutput(j)(k) -= learningRate * outputError(k) * hiddenOutput(j)
        }
        for (k <- biasOutput.indices) {
          biasOutput(k) -= learningRate * outputError(k)
        }
        
        for (j <- weightsInputHidden.indices; k <- weightsInputHidden(j).indices) {
          weightsInputHidden(j)(k) -= learningRate * hiddenError(k) * input(j)
        }
        for (k <- biasHidden.indices) {
          biasHidden(k) -= learningRate * hiddenError(k)
        }
      }
      
      if ((epoch + 1) % 20 == 0) {
        println(s"  Epoch ${epoch + 1}/$epochs - Loss: ${totalLoss / X.length}")
      }
    }
    
    NeuralNetworkModel(weightsInputHidden, weightsHiddenOutput, biasHidden, biasOutput)
  }
}

case class NeuralNetworkModel(
  weightsInputHidden: Matrix,
  weightsHiddenOutput: Matrix,
  biasHidden: Vector,
  biasOutput: Vector
) {
  
  private def sigmoid(z: Double): Double = 1.0 / (1.0 + exp(-z))
  
  def predict(input: Vector): Vector = {
    val hiddenSize = biasHidden.length
    val hiddenInput = (0 until hiddenSize).map { j =>
      input.indices.map(k => input(k) * weightsInputHidden(k)(j)).sum + biasHidden(j)
    }.toArray
    val hiddenOutput = hiddenInput.map(sigmoid)
    
    val outputInput = biasOutput.indices.map { j =>
      hiddenOutput.indices.map(k => hiddenOutput(k) * weightsHiddenOutput(k)(j)).sum + biasOutput(j)
    }.toArray
    
    outputInput.map(sigmoid)
  }
  
  def predict(X: Matrix): Matrix = X.map(predict)
}

/**
 * K-Means Clustering
 */
case class KMeans(k: Int, maxIterations: Int = 100) {
  
  private val random = new Random(42)
  
  def fit(X: Matrix): KMeansModel = {
    // Initialize centroids randomly
    var centroids = X.take(k)
    var assignments = Array.fill(X.length)(0)
    var converged = false
    var iteration = 0
    
    while (!converged && iteration < maxIterations) {
      // Assign points to nearest centroid
      val newAssignments = X.map { point =>
        centroids.indices.minBy(i => distance(point, centroids(i)))
      }
      
      // Check convergence
      converged = newAssignments.zip(assignments).forall { case (a, b) => a == b }
      assignments = newAssignments
      
      // Update centroids
      centroids = (0 until k).map { i =>
        val clusterPoints = X.zip(assignments).filter(_._2 == i).map(_._1)
        if (clusterPoints.nonEmpty) {
          clusterPoints.head.indices.map { j =>
            clusterPoints.map(_(j)).sum / clusterPoints.length
          }.toArray
        } else {
          centroids(i)
        }
      }.toArray
      
      iteration += 1
    }
    
    KMeansModel(centroids, assignments)
  }
}

case class KMeansModel(centroids: Matrix, assignments: Array[Int]) {
  def predict(x: Vector): Int = 
    centroids.indices.minBy(i => distance(x, centroids(i)))
  
  def predict(X: Matrix): Array[Int] = 
    X.map(predict)
}

/**
 * Demo and Testing
 */
object MachineLearning {
  def main(args: Array[String]): Unit = {
    println("╔════════════════════════════════════════════════════════════╗")
    println("║        Machine Learning Algorithms from Scratch           ║")
    println("╚════════════════════════════════════════════════════════════╝\n")
    
    // Linear Regression Demo
    println("═══════════ 1. Linear Regression ═══════════\n")
    val XLinear = Array(
      Array(1.0), Array(2.0), Array(3.0), Array(4.0), Array(5.0),
      Array(6.0), Array(7.0), Array(8.0), Array(9.0), Array(10.0)
    )
    val yLinear = Array(2.1, 4.2, 6.1, 8.3, 10.2, 12.1, 14.3, 16.0, 18.2, 20.1)
    
    println("Training linear regression on y = 2x + noise...")
    val linearModel = LinearRegression(learningRate = 0.01, iterations = 1000).fit(XLinear, yLinear)
    println(f"Learned weights: ${linearModel.weights.mkString("[", ", ", "]")}")
    println(f"Learned bias: ${linearModel.bias}%.3f")
    println(f"R² score: ${linearModel.score(XLinear, yLinear)}%.4f")
    
    println("\nPredictions:")
    val testInputs = Array(Array(11.0), Array(12.0), Array(15.0))
    testInputs.foreach { x =>
      val pred = linearModel.predict(x)
      println(f"  x = ${x(0)}%.0f => predicted y = $pred%.2f")
    }
    
    // Logistic Regression Demo
    println("\n═══════════ 2. Logistic Regression ═══════════\n")
    val XLogistic = Array(
      Array(1.0, 2.0), Array(2.0, 3.0), Array(3.0, 3.0), Array(6.0, 5.0),
      Array(7.0, 8.0), Array(8.0, 7.0), Array(1.5, 2.5), Array(7.5, 8.5)
    )
    val yLogistic = Array(0.0, 0.0, 0.0, 1.0, 1.0, 1.0, 0.0, 1.0)
    
    println("Training logistic regression for binary classification...")
    val logisticModel = LogisticRegression(learningRate = 0.1, iterations = 1000).fit(XLogistic, yLogistic)
    println(f"Learned weights: ${logisticModel.weights.mkString("[", ", ", "]")}")
    println(f"Learned bias: ${logisticModel.bias}%.3f")
    println(f"Training accuracy: ${logisticModel.accuracy(XLogistic, yLogistic)}%.4f")
    
    println("\nPredictions:")
    val testLogistic = Array(Array(2.0, 2.5), Array(7.0, 7.5), Array(5.0, 5.0))
    testLogistic.foreach { x =>
      val prob = logisticModel.predictProba(x)
      val cls = logisticModel.predict(x)
      println(f"  x = ${x.mkString("[", ", ", "]")} => class = $cls (probability = $prob%.3f)")
    }
    
    // Neural Network Demo
    println("\n═══════════ 3. Neural Network ═══════════\n")
    val XNN = Array(
      Array(0.0, 0.0), Array(0.0, 1.0), Array(1.0, 0.0), Array(1.0, 1.0)
    )
    val yNN = Array(
      Array(0.0), Array(1.0), Array(1.0), Array(0.0)
    )
    
    println("Training neural network to learn XOR function...")
    val nn = NeuralNetwork(inputSize = 2, hiddenSize = 4, outputSize = 1, learningRate = 0.5, epochs = 100)
    val nnModel = nn.train(XNN, yNN)
    
    println("\nPredictions:")
    XNN.zip(yNN).foreach { case (input, expected) =>
      val output = nnModel.predict(input)
      val prediction = if (output(0) >= 0.5) 1 else 0
      println(f"  ${input.mkString("[", ", ", "]")} => ${output(0)}%.3f (rounded: $prediction, expected: ${expected(0).toInt})")
    }
    
    // K-Means Clustering Demo
    println("\n═══════════ 4. K-Means Clustering ═══════════\n")
    val random = new Random(42)
    val cluster1 = Array.fill(20)(Array(random.nextGaussian() + 2, random.nextGaussian() + 2))
    val cluster2 = Array.fill(20)(Array(random.nextGaussian() + 8, random.nextGaussian() + 8))
    val XKMeans = cluster1 ++ cluster2
    
    println("Performing K-Means clustering with k=2...")
    val kmeansModel = KMeans(k = 2, maxIterations = 100).fit(XKMeans)
    
    println(f"\nCentroids:")
    kmeansModel.centroids.zipWithIndex.foreach { case (centroid, i) =>
      println(f"  Cluster $i: ${centroid.mkString("[", ", ", "]")}")
    }
    
    val clusterCounts = kmeansModel.assignments.groupBy(identity).mapValues(_.length)
    println(f"\nCluster sizes:")
    clusterCounts.toSeq.sortBy(_._1).foreach { case (cluster, count) =>
      println(f"  Cluster $cluster: $count points")
    }
    
    println("\n═══════════ Summary ═══════════\n")
    println("Implemented algorithms:")
    println("  ✓ Linear Regression with gradient descent")
    println("  ✓ Logistic Regression for classification")
    println("  ✓ Neural Network with backpropagation")
    println("  ✓ K-Means clustering")
    println("\nAll algorithms use functional programming patterns:")
    println("  • Immutable data structures")
    println("  • Pure functions (where possible)")
    println("  • Pattern matching and case classes")
  }
}

/**
 * DesignPatterns.scala
 * 
 * Comprehensive implementation of classic design patterns using Scala idioms.
 * Demonstrates how Scala's features (traits, objects, case classes, implicits)
 * make patterns more elegant and type-safe than traditional OOP languages.
 * 
 * Patterns included:
 * 1. Singleton - Using Scala objects
 * 2. Factory - Using apply methods and companion objects
 * 3. Observer - Using functional callbacks and traits
 * 4. Strategy - Using function parameters and traits
 * 5. Decorator - Using implicit classes and wrapper pattern
 * 6. Builder - Using case class copy and fluent API
 * 7. Adapter - Using implicit conversions
 * 
 * Compile: scalac DesignPatterns.scala
 * Or use: scala-cli DesignPatterns.scala
 * Run: scala DesignPatterns
 */

import scala.collection.mutable
import scala.util.{Try, Success, Failure}

// ============================================================================
// 1. SINGLETON PATTERN
// ============================================================================

/**
 * Singleton using Scala's object keyword.
 * Thread-safe and lazy by default.
 */
object Logger {
  private val logs = mutable.ListBuffer[String]()
  
  def log(message: String): Unit = synchronized {
    val timestamp = System.currentTimeMillis()
    val entry = s"[$timestamp] $message"
    logs += entry
    println(entry)
  }
  
  def getLogs: List[String] = synchronized {
    logs.toList
  }
  
  def clear(): Unit = synchronized {
    logs.clear()
  }
}

/**
 * Singleton with lazy initialization for expensive resources
 */
object DatabaseConnection {
  private lazy val connection: Connection = {
    Logger.log("Initializing database connection...")
    new Connection("jdbc:postgresql://localhost:5432/mydb")
  }
  
  def getConnection: Connection = connection
  
  class Connection(url: String) {
    Logger.log(s"Connected to $url")
    def execute(query: String): String = s"Executed: $query"
  }
}

// ============================================================================
// 2. FACTORY PATTERN
// ============================================================================

/** Product hierarchy */
sealed trait Vehicle {
  def describe: String
  def maxSpeed: Int
}

case class Car(brand: String, model: String, speed: Int) extends Vehicle {
  override def describe: String = s"Car: $brand $model"
  override def maxSpeed: Int = speed
}

case class Motorcycle(brand: String, speed: Int) extends Vehicle {
  override def describe: String = s"Motorcycle: $brand"
  override def maxSpeed: Int = speed
}

case class Truck(brand: String, capacity: Int, speed: Int) extends Vehicle {
  override def describe: String = s"Truck: $brand (${capacity}kg capacity)"
  override def maxSpeed: Int = speed
}

/** Factory using companion object and apply methods */
object Vehicle {
  // Factory method using pattern matching
  def apply(vehicleType: String, params: Map[String, Any]): Option[Vehicle] = {
    vehicleType.toLowerCase match {
      case "car" =>
        for {
          brand <- params.get("brand").map(_.toString)
          model <- params.get("model").map(_.toString)
          speed <- params.get("speed").map(_.toString.toInt)
        } yield Car(brand, model, speed)
        
      case "motorcycle" =>
        for {
          brand <- params.get("brand").map(_.toString)
          speed <- params.get("speed").map(_.toString.toInt)
        } yield Motorcycle(brand, speed)
        
      case "truck" =>
        for {
          brand <- params.get("brand").map(_.toString)
          capacity <- params.get("capacity").map(_.toString.toInt)
          speed <- params.get("speed").map(_.toString.toInt)
        } yield Truck(brand, capacity, speed)
        
      case _ => None
    }
  }
  
  // Convenience factory methods
  def createCar(brand: String, model: String, speed: Int = 180): Car = 
    Car(brand, model, speed)
  
  def createMotorcycle(brand: String, speed: Int = 200): Motorcycle = 
    Motorcycle(brand, speed)
}

// ============================================================================
// 3. OBSERVER PATTERN
// ============================================================================

/** Observer trait */
trait Observer[-T] {
  def update(subject: T): Unit
}

/** Subject trait for observable objects */
trait Subject[T] {
  self: T =>
  
  private val observers = mutable.Set[Observer[T]]()
  
  def subscribe(observer: Observer[T]): Unit = {
    observers += observer
  }
  
  def unsubscribe(observer: Observer[T]): Unit = {
    observers -= observer
  }
  
  protected def notifyObservers(): Unit = {
    observers.foreach(_.update(self))
  }
}

/** Stock price observable */
class Stock(var symbol: String, private var _price: Double) extends Subject[Stock] {
  def price: Double = _price
  
  def updatePrice(newPrice: Double): Unit = {
    if (newPrice != _price) {
      _price = newPrice
      Logger.log(s"$symbol price changed to $$$newPrice")
      notifyObservers()
    }
  }
}

/** Concrete observers */
class StockDisplay(name: String) extends Observer[Stock] {
  override def update(stock: Stock): Unit = {
    Logger.log(s"[$name] ${stock.symbol} is now at $$${stock.price}")
  }
}

class StockAlert(threshold: Double) extends Observer[Stock] {
  override def update(stock: Stock): Unit = {
    if (stock.price > threshold) {
      Logger.log(s"[ALERT] ${stock.symbol} exceeded threshold: $$${stock.price} > $$$threshold")
    }
  }
}

// Functional observer using lambdas
object FunctionalObserver {
  def apply[T](f: T => Unit): Observer[T] = new Observer[T] {
    override def update(subject: T): Unit = f(subject)
  }
}

// ============================================================================
// 4. STRATEGY PATTERN
// ============================================================================

/** Strategy trait */
trait PaymentStrategy {
  def pay(amount: Double): String
}

/** Concrete strategies */
class CreditCardPayment(cardNumber: String) extends PaymentStrategy {
  override def pay(amount: Double): String = 
    s"Paid $$$amount using Credit Card ending in ${cardNumber.takeRight(4)}"
}

class PayPalPayment(email: String) extends PaymentStrategy {
  override def pay(amount: Double): String = 
    s"Paid $$$amount using PayPal account $email"
}

class BitcoinPayment(address: String) extends PaymentStrategy {
  override def pay(amount: Double): String = 
    s"Paid $$$amount using Bitcoin to address ${address.take(10)}..."
}

/** Context using strategy */
class ShoppingCart {
  private val items = mutable.ListBuffer[(String, Double)]()
  
  def addItem(name: String, price: Double): Unit = {
    items += ((name, price))
  }
  
  def total: Double = items.map(_._2).sum
  
  def checkout(strategy: PaymentStrategy): String = {
    val amount = total
    if (amount > 0) {
      val result = strategy.pay(amount)
      items.clear()
      result
    } else {
      "Cart is empty"
    }
  }
}

// Functional strategy using function parameters
object Sorter {
  def sort[T](items: List[T], strategy: (T, T) => Boolean): List[T] = {
    items.sortWith(strategy)
  }
}

// ============================================================================
// 5. DECORATOR PATTERN
// ============================================================================

/** Component trait */
trait Coffee {
  def cost: Double
  def description: String
}

/** Concrete component */
class SimpleCoffee extends Coffee {
  override def cost: Double = 2.0
  override def description: String = "Simple Coffee"
}

/** Decorator base */
abstract class CoffeeDecorator(coffee: Coffee) extends Coffee {
  override def cost: Double = coffee.cost
  override def description: String = coffee.description
}

/** Concrete decorators */
class MilkDecorator(coffee: Coffee) extends CoffeeDecorator(coffee) {
  override def cost: Double = super.cost + 0.5
  override def description: String = super.description + ", Milk"
}

class SugarDecorator(coffee: Coffee) extends CoffeeDecorator(coffee) {
  override def cost: Double = super.cost + 0.2
  override def description: String = super.description + ", Sugar"
}

class WhippedCreamDecorator(coffee: Coffee) extends CoffeeDecorator(coffee) {
  override def cost: Double = super.cost + 0.7
  override def description: String = super.description + ", Whipped Cream"
}

// Scala idiomatic decorator using implicit classes
object RichDecorators {
  implicit class RichString(s: String) {
    def quote: String = s"\"$s\""
    def brackets: String = s"[$s]"
    def repeat(n: Int): String = s * n
  }
  
  implicit class RichInt(n: Int) {
    def squared: Int = n * n
    def cubed: Int = n * n * n
    def isEven: Boolean = n % 2 == 0
    def isOdd: Boolean = !isEven
  }
}

// ============================================================================
// 6. BUILDER PATTERN
// ============================================================================

/** Using case class copy for immutable builder */
case class Computer(
  cpu: String = "Intel i5",
  ram: Int = 8,
  storage: Int = 256,
  gpu: Option[String] = None,
  os: String = "Linux"
) {
  override def toString: String = {
    val gpuStr = gpu.map(g => s", GPU: $g").getOrElse("")
    s"Computer(CPU: $cpu, RAM: ${ram}GB, Storage: ${storage}GB$gpuStr, OS: $os)"
  }
}

/** Fluent builder using mutable state */
class ComputerBuilder {
  private var cpu: String = "Intel i5"
  private var ram: Int = 8
  private var storage: Int = 256
  private var gpu: Option[String] = None
  private var os: String = "Linux"
  
  def withCPU(cpu: String): ComputerBuilder = {
    this.cpu = cpu
    this
  }
  
  def withRAM(ram: Int): ComputerBuilder = {
    this.ram = ram
    this
  }
  
  def withStorage(storage: Int): ComputerBuilder = {
    this.storage = storage
    this
  }
  
  def withGPU(gpu: String): ComputerBuilder = {
    this.gpu = Some(gpu)
    this
  }
  
  def withOS(os: String): ComputerBuilder = {
    this.os = os
    this
  }
  
  def build(): Computer = Computer(cpu, ram, storage, gpu, os)
}

object ComputerBuilder {
  def apply(): ComputerBuilder = new ComputerBuilder()
}

// ============================================================================
// 7. ADAPTER PATTERN
// ============================================================================

/** Target interface */
trait MediaPlayer {
  def play(fileName: String): Unit
}

/** Adaptee with incompatible interface */
class AdvancedMediaPlayer {
  def playVlc(fileName: String): Unit = 
    Logger.log(s"Playing VLC file: $fileName")
  
  def playMp4(fileName: String): Unit = 
    Logger.log(s"Playing MP4 file: $fileName")
}

/** Adapter */
class MediaAdapter(fileType: String) extends MediaPlayer {
  private val advancedPlayer = new AdvancedMediaPlayer()
  
  override def play(fileName: String): Unit = {
    fileType.toLowerCase match {
      case "vlc" => advancedPlayer.playVlc(fileName)
      case "mp4" => advancedPlayer.playMp4(fileName)
      case _ => Logger.log(s"Unsupported format: $fileType")
    }
  }
}

/** Client class */
class AudioPlayer extends MediaPlayer {
  override def play(fileName: String): Unit = {
    val extension = fileName.split("\\.").lastOption.getOrElse("")
    
    extension.toLowerCase match {
      case "mp3" => Logger.log(s"Playing MP3 file: $fileName")
      case "vlc" | "mp4" => new MediaAdapter(extension).play(fileName)
      case _ => Logger.log(s"Invalid media format: $extension")
    }
  }
}

// Adapter using implicit conversions
object ImplicitAdapters {
  case class Celsius(value: Double)
  case class Fahrenheit(value: Double)
  
  implicit def celsiusToFahrenheit(c: Celsius): Fahrenheit = 
    Fahrenheit(c.value * 9.0 / 5.0 + 32)
  
  implicit def fahrenheitToCelsius(f: Fahrenheit): Celsius = 
    Celsius((f.value - 32) * 5.0 / 9.0)
  
  def printTemperature(f: Fahrenheit): Unit = 
    println(s"Temperature: ${f.value}°F")
}

// ============================================================================
// MAIN DEMO
// ============================================================================

object DesignPatterns extends App {
  
  println("=" * 70)
  println("DESIGN PATTERNS IN SCALA")
  println("=" * 70)
  
  // 1. Singleton Pattern
  println("\n1. SINGLETON PATTERN")
  println("-" * 70)
  Logger.log("Testing singleton pattern")
  Logger.log("Logger is thread-safe and globally accessible")
  val conn = DatabaseConnection.getConnection
  println(conn.execute("SELECT * FROM users"))
  
  // 2. Factory Pattern
  println("\n2. FACTORY PATTERN")
  println("-" * 70)
  val car = Vehicle.createCar("Toyota", "Camry", 200)
  Logger.log(s"${car.describe} - Max speed: ${car.maxSpeed} km/h")
  
  val truck = Vehicle("truck", Map(
    "brand" -> "Ford",
    "capacity" -> 5000,
    "speed" -> 120
  ))
  truck.foreach(v => Logger.log(s"${v.describe} - Max speed: ${v.maxSpeed} km/h"))
  
  // 3. Observer Pattern
  println("\n3. OBSERVER PATTERN")
  println("-" * 70)
  val stock = new Stock("AAPL", 150.0)
  val display1 = new StockDisplay("Terminal-1")
  val display2 = new StockDisplay("Terminal-2")
  val alert = new StockAlert(160.0)
  
  stock.subscribe(display1)
  stock.subscribe(display2)
  stock.subscribe(alert)
  
  // Functional observer
  stock.subscribe(FunctionalObserver[Stock] { s =>
    Logger.log(s"[Lambda Observer] Stock update: ${s.symbol} = ${s.price}")
  })
  
  stock.updatePrice(155.0)
  stock.updatePrice(165.0)
  
  // 4. Strategy Pattern
  println("\n4. STRATEGY PATTERN")
  println("-" * 70)
  val cart = new ShoppingCart()
  cart.addItem("Book", 29.99)
  cart.addItem("Pen", 2.50)
  cart.addItem("Notebook", 5.99)
  
  Logger.log(s"Total: $$${cart.total}")
  Logger.log(cart.checkout(new CreditCardPayment("1234-5678-9012-3456")))
  
  cart.addItem("Mouse", 25.00)
  Logger.log(cart.checkout(new PayPalPayment("user@example.com")))
  
  // Functional strategy
  val numbers = List(5, 2, 8, 1, 9, 3)
  val ascending = Sorter.sort(numbers, (a, b) => a < b)
  val descending = Sorter.sort(numbers, (a, b) => a > b)
  Logger.log(s"Ascending: $ascending")
  Logger.log(s"Descending: $descending")
  
  // 5. Decorator Pattern
  println("\n5. DECORATOR PATTERN")
  println("-" * 70)
  var coffee: Coffee = new SimpleCoffee()
  Logger.log(s"${coffee.description} - $$${"%.2f".format(coffee.cost)}")
  
  coffee = new MilkDecorator(coffee)
  Logger.log(s"${coffee.description} - $$${"%.2f".format(coffee.cost)}")
  
  coffee = new SugarDecorator(coffee)
  coffee = new WhippedCreamDecorator(coffee)
  Logger.log(s"${coffee.description} - $$${"%.2f".format(coffee.cost)}")
  
  // Implicit class decorators
  import RichDecorators._
  Logger.log("Hello".quote)
  Logger.log("Status".brackets)
  Logger.log(s"3 squared = ${3.squared}")
  Logger.log(s"5 is even: ${5.isEven}")
  
  // 6. Builder Pattern
  println("\n6. BUILDER PATTERN")
  println("-" * 70)
  // Using case class copy
  val basicPC = Computer()
  val gamingPC = basicPC.copy(
    cpu = "Intel i9",
    ram = 32,
    storage = 1024,
    gpu = Some("NVIDIA RTX 4090")
  )
  Logger.log(gamingPC.toString)
  
  // Using fluent builder
  val workstation = ComputerBuilder()
    .withCPU("AMD Ryzen 9")
    .withRAM(64)
    .withStorage(2048)
    .withGPU("AMD Radeon Pro")
    .withOS("Ubuntu")
    .build()
  Logger.log(workstation.toString)
  
  // 7. Adapter Pattern
  println("\n7. ADAPTER PATTERN")
  println("-" * 70)
  val player = new AudioPlayer()
  player.play("song.mp3")
  player.play("video.mp4")
  player.play("movie.vlc")
  player.play("podcast.avi")
  
  // Implicit adapter
  import ImplicitAdapters._
  val temp = Celsius(25.0)
  printTemperature(temp) // Implicitly converted to Fahrenheit
  
  println("\n" + "=" * 70)
  println("All patterns demonstrated successfully!")
  println("=" * 70)
}

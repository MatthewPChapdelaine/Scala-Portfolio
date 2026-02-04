import org.scalatest.funsuite.AnyFunSuite

class MainTest extends AnyFunSuite {
  test("greet returns greeting for Alice") {
    assert(Main.greet("Alice") == "Hello, Alice!")
  }

  test("greet returns greeting for Bob") {
    assert(Main.greet("Bob") == "Hello, Bob!")
  }

  test("greet with empty string") {
    assert(Main.greet("") == "Hello, !")
  }
}

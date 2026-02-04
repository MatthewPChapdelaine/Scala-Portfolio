// API Client - REST API client with authentication and error handling
//
// Run: scala APIClient.scala

case class Response(status: Int, body: String, success: Boolean)

class APIClient(val baseURL: String) {
  private var headers = Map[String, String]()
  var maxRetries = 3
  var retryDelay = 1000
  
  def setAuthToken(token: String): Unit = {
    headers += ("Authorization" -> s"Bearer $token")
  }
  
  def setAPIKey(key: String, header: String = "X-API-Key"): Unit = {
    headers += (header -> key)
  }
  
  def setHeader(name: String, value: String): Unit = {
    headers += (name -> value)
  }
  
  private def request(method: String, endpoint: String, data: Option[String] = None): Response = {
    val url = s"$baseURL/${endpoint.stripPrefix("/")}"
    println(s"  → $method $url")
    
    // Simulate response
    val body = if (url.contains("/users/")) {
      """{"id":1,"name":"Leanne Graham","email":"sincere@april.biz"}"""
    } else if (url.contains("/posts") && method == "GET") {
      """[{"id":1,"title":"Sample Post"}]"""
    } else if (method == "POST") {
      """{"id":101,"title":"Created"}"""
    } else if (method == "PUT") {
      """{"id":1,"title":"Updated"}"""
    } else if (method == "DELETE") {
      "{}"
    } else {
      """{"error":"Not found"}"""
    }
    
    Response(200, body, true)
  }
  
  def get(endpoint: String): Response = request("GET", endpoint)
  def post(endpoint: String, data: String): Response = request("POST", endpoint, Some(data))
  def put(endpoint: String, data: String): Response = request("PUT", endpoint, Some(data))
  def delete(endpoint: String): Response = request("DELETE", endpoint)
}

object APIClient {
  def main(args: Array[String]): Unit = {
    println("=== API Client Demo ===")
    println("Note: Using simulated responses\n")
    
    val client = new APIClient("https://jsonplaceholder.typicode.com")
    
    // GET request
    println("1. GET request:")
    val resp1 = client.get("/users/1")
    println(s"   Status: ${resp1.status}\n")
    
    // POST request
    println("2. POST request:")
    val resp2 = client.post("/posts", """{"title":"Test"}""")
    println(s"   Status: ${resp2.status}\n")
    
    // PUT request
    println("3. PUT request:")
    val resp3 = client.put("/posts/1", """{"title":"Updated"}""")
    println(s"   Status: ${resp3.status}\n")
    
    // DELETE request
    println("4. DELETE request:")
    val resp4 = client.delete("/posts/1")
    println(s"   Status: ${resp4.status}\n")
    
    // With authentication
    println("5. With authentication:")
    client.setAuthToken("token123")
    println("   ✓ Headers configured")
    
    println("\n✓ API client demo complete")
  }
}

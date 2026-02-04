// Web Scraper - Make HTTP requests and parse HTML/JSON responses
//
// Run: scala WebScraper.scala

case class Response(status: Int, body: String)

object WebScraper {
  def httpGet(url: String): Response = {
    println(s"  → Making request to $url")
    
    val body = if (url.contains("jsonplaceholder") && url.contains("/users/")) {
      """{"id":1,"name":"Leanne Graham","email":"sincere@april.biz"}"""
    } else if (url.contains("jsonplaceholder") && url.contains("/posts")) {
      """[{"id":1,"title":"Sample Post","userId":1}]"""
    } else if (url.contains("example.com")) {
      "<html><head><title>Example Domain</title></head><body><h1>Example</h1></body></html>"
    } else {
      "<html><body>Not found</body></html>"
    }
    
    Response(200, body)
  }
  
  def extractTitle(html: String): Option[String] = {
    val pattern = """<title[^>]*>(.*?)</title>""".r
    pattern.findFirstMatchIn(html).map(_.group(1))
  }
  
  def extractLinks(html: String): List[(String, String)] = {
    val pattern = """<a\s+[^>]*href="([^"]*)"[^>]*>([^<]*)</a>""".r
    pattern.findAllMatchIn(html).map { m =>
      (m.group(1), m.group(2).trim)
    }.toList
  }
  
  def main(args: Array[String]): Unit = {
    println("=== Web Scraper Demo ===")
    println("Note: Using simulated responses\n")
    
    // Example 1: Fetch JSON
    println("1. Fetching JSON from API:")
    val resp1 = httpGet("https://jsonplaceholder.typicode.com/users/1")
    println(s"   Status: ${resp1.status}")
    println(s"   Body: ${resp1.body.take(50)}...\n")
    
    // Example 2: Fetch HTML
    println("2. Fetching HTML page:")
    val resp2 = httpGet("https://example.com")
    val title = extractTitle(resp2.body)
    println(s"   Title: $title")
    
    println("\n✓ Scraping demo complete")
  }
}

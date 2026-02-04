package views

import scalatags.Text.all._
import models._
import java.time.format.DateTimeFormatter

object Templates {
  
  private val dateFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy")
  
  def layout(title: String, currentUser: Option[User] = None)(content: Frag*): String = {
    html(
      head(
        meta(charset := "utf-8"),
        meta(name := "viewport", content := "width=device-width, initial-scale=1"),
        tag("title")(title),
        style(css)
      ),
      body(
        header(cls := "header")(
          div(cls := "container")(
            h1(cls := "logo")(a(href := "/")("Blog Engine")),
            nav(
              currentUser match {
                case Some(user) =>
                  frag(
                    a(href := "/posts/new")("New Post"),
                    if (user.isAdmin) a(href := "/admin")("Admin") else frag(),
                    span(s"Welcome, ${user.username}"),
                    a(href := "/logout")("Logout")
                  )
                case None =>
                  frag(
                    a(href := "/login")("Login"),
                    a(href := "/register")("Register")
                  )
              }
            )
          )
        ),
        div(cls := "container")(content),
        footer(cls := "footer")(
          div(cls := "container")(
            p("Blog Engine - Built with Scala, Http4s, and Slick")
          )
        )
      )
    ).render
  }
  
  def homePage(posts: Seq[PostWithAuthor]): String = {
    layout("Home")(
      h2("Recent Posts"),
      div(cls := "posts")(
        posts.map { pwa =>
          article(cls := "post-preview")(
            h3(a(href := s"/posts/${pwa.post.slug}")(pwa.post.title)),
            p(cls := "meta")(
              s"By ${pwa.author.username} on ${dateFormatter.format(pwa.post.createdAt)}"
            ),
            p(pwa.post.excerpt),
            div(cls := "post-footer")(
              a(href := s"/posts/${pwa.post.slug}")("Read more →"),
              span(s"${pwa.commentCount} comments")
            )
          )
        }
      )
    )
  }
  
  def postPage(pwa: PostWithAuthor, comments: Seq[(Comment, User)], currentUser: Option[User], renderedContent: String): String = {
    layout(pwa.post.title, currentUser)(
      article(cls := "post")(
        h2(pwa.post.title),
        p(cls := "meta")(
          s"By ${pwa.author.username} on ${dateFormatter.format(pwa.post.createdAt)}"
        ),
        div(cls := "content")(raw(renderedContent)),
        hr
      ),
      section(cls := "comments")(
        h3(s"Comments (${comments.length})"),
        currentUser match {
          case Some(_) =>
            form(action := s"/posts/${pwa.post.slug}/comments", method := "post")(
              textarea(name := "content", placeholder := "Add a comment...", required),
              button(`type` := "submit")("Post Comment")
            )
          case None =>
            p(a(href := "/login")("Login"), " to comment")
        },
        div(cls := "comment-list")(
          comments.map { case (comment, author) =>
            div(cls := "comment")(
              p(cls := "comment-meta")(
                strong(author.username),
                " - ",
                dateFormatter.format(comment.createdAt)
              ),
              p(comment.content)
            )
          }
        )
      )
    )
  }
  
  def loginPage(error: Option[String] = None): String = {
    layout("Login")(
      h2("Login"),
      error.map(e => div(cls := "error")(e)).getOrElse(frag()),
      form(action := "/login", method := "post")(
        div(cls := "form-group")(
          label(`for` := "username")("Username:"),
          input(`type` := "text", name := "username", id := "username", required)
        ),
        div(cls := "form-group")(
          label(`for` := "password")("Password:"),
          input(`type` := "password", name := "password", id := "password", required)
        ),
        button(`type` := "submit")("Login")
      ),
      p("Don't have an account? ", a(href := "/register")("Register here"))
    )
  }
  
  def registerPage(error: Option[String] = None): String = {
    layout("Register")(
      h2("Register"),
      error.map(e => div(cls := "error")(e)).getOrElse(frag()),
      form(action := "/register", method := "post")(
        div(cls := "form-group")(
          label(`for` := "username")("Username:"),
          input(`type` := "text", name := "username", id := "username", required)
        ),
        div(cls := "form-group")(
          label(`for` := "email")("Email:"),
          input(`type` := "email", name := "email", id := "email", required)
        ),
        div(cls := "form-group")(
          label(`for` := "password")("Password:"),
          input(`type` := "password", name := "password", id := "password", required)
        ),
        button(`type` := "submit")("Register")
      )
    )
  }
  
  def newPostPage(user: User): String = {
    layout("New Post", Some(user))(
      h2("Create New Post"),
      form(action := "/posts", method := "post")(
        div(cls := "form-group")(
          label(`for` := "title")("Title:"),
          input(`type` := "text", name := "title", id := "title", required)
        ),
        div(cls := "form-group")(
          label(`for` := "content")("Content (Markdown):"),
          textarea(name := "content", id := "content", rows := 20, required)
        ),
        div(cls := "form-group")(
          label(`for` := "excerpt")("Excerpt (optional):"),
          textarea(name := "excerpt", id := "excerpt", rows := 3)
        ),
        div(cls := "form-group")(
          label(
            input(`type` := "checkbox", name := "published", value := "true"),
            " Publish immediately"
          )
        ),
        button(`type` := "submit")("Create Post")
      )
    )
  }
  
  private val css = """
    * { margin: 0; padding: 0; box-sizing: border-box; }
    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; line-height: 1.6; color: #333; }
    .container { max-width: 800px; margin: 0 auto; padding: 0 20px; }
    .header { background: #2c3e50; color: white; padding: 1rem 0; margin-bottom: 2rem; }
    .header .container { display: flex; justify-content: space-between; align-items: center; }
    .logo a { color: white; text-decoration: none; font-size: 1.5rem; font-weight: bold; }
    nav a, nav span { color: white; margin-left: 1rem; text-decoration: none; }
    nav a:hover { text-decoration: underline; }
    .posts { margin: 2rem 0; }
    .post-preview { margin-bottom: 2rem; padding-bottom: 2rem; border-bottom: 1px solid #eee; }
    .post-preview h3 a { color: #2c3e50; text-decoration: none; }
    .post-preview h3 a:hover { color: #3498db; }
    .meta { color: #7f8c8d; font-size: 0.9rem; margin: 0.5rem 0; }
    .post-footer { display: flex; justify-content: space-between; margin-top: 1rem; color: #7f8c8d; }
    .post { margin: 2rem 0; }
    .content { margin: 2rem 0; }
    .content img { max-width: 100%; }
    .content pre { background: #f4f4f4; padding: 1rem; overflow-x: auto; }
    .comments { margin: 3rem 0; }
    .comment { background: #f9f9f9; padding: 1rem; margin: 1rem 0; border-radius: 4px; }
    .comment-meta { color: #7f8c8d; font-size: 0.9rem; margin-bottom: 0.5rem; }
    .form-group { margin-bottom: 1rem; }
    label { display: block; margin-bottom: 0.5rem; font-weight: 600; }
    input[type="text"], input[type="email"], input[type="password"], textarea { width: 100%; padding: 0.5rem; border: 1px solid #ddd; border-radius: 4px; font-size: 1rem; }
    button { background: #3498db; color: white; border: none; padding: 0.75rem 1.5rem; border-radius: 4px; cursor: pointer; font-size: 1rem; }
    button:hover { background: #2980b9; }
    .error { background: #e74c3c; color: white; padding: 1rem; margin-bottom: 1rem; border-radius: 4px; }
    .footer { background: #f4f4f4; padding: 2rem 0; margin-top: 4rem; text-align: center; color: #7f8c8d; }
  """
}

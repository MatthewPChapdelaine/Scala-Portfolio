name := "blog-engine"
version := "1.0.0"
scalaVersion := "2.13.12"

val Http4sVersion = "0.23.23"
val CirceVersion = "0.14.6"
val SlickVersion = "3.4.1"
val CatsVersion = "2.10.0"
val CatsEffectVersion = "3.5.2"

libraryDependencies ++= Seq(
  // HTTP Server
  "org.http4s" %% "http4s-dsl" % Http4sVersion,
  "org.http4s" %% "http4s-ember-server" % Http4sVersion,
  "org.http4s" %% "http4s-ember-client" % Http4sVersion,
  "org.http4s" %% "http4s-circe" % Http4sVersion,
  
  // JSON
  "io.circe" %% "circe-generic" % CirceVersion,
  "io.circe" %% "circe-parser" % CirceVersion,
  "io.circe" %% "circe-literal" % CirceVersion,
  
  // Database
  "com.typesafe.slick" %% "slick" % SlickVersion,
  "com.typesafe.slick" %% "slick-hikaricp" % SlickVersion,
  "org.xerial" % "sqlite-jdbc" % "3.43.0.0",
  
  // Cats
  "org.typelevel" %% "cats-core" % CatsVersion,
  "org.typelevel" %% "cats-effect" % CatsEffectVersion,
  
  // Markdown
  "org.commonmark" % "commonmark" % "0.21.0",
  
  // Logging
  "ch.qos.logback" % "logback-classic" % "1.4.11",
  "org.typelevel" %% "log4cats-slf4j" % "2.6.0",
  
  // ScalaTags for HTML
  "com.lihaoyi" %% "scalatags" % "0.12.0",
  
  // BCrypt for password hashing
  "com.github.t3hnar" %% "scala-bcrypt" % "4.3.0"
)

scalacOptions ++= Seq(
  "-deprecation",
  "-feature",
  "-unchecked",
  "-Xfatal-warnings"
)

fork := true

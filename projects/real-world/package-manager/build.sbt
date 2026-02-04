name := "package-manager"
version := "1.0.0"
scalaVersion := "2.13.12"

val CirceVersion = "0.14.6"
val CatsVersion = "2.10.0"
val CatsEffectVersion = "3.5.2"

libraryDependencies ++= Seq(
  // JSON
  "io.circe" %% "circe-core" % CirceVersion,
  "io.circe" %% "circe-generic" % CirceVersion,
  "io.circe" %% "circe-parser" % CirceVersion,
  "io.circe" %% "circe-yaml" % "0.15.1",
  
  // CLI
  "com.monovore" %% "decline" % "2.4.1",
  "com.monovore" %% "decline-effect" % "2.4.1",
  
  // Cats
  "org.typelevel" %% "cats-core" % CatsVersion,
  "org.typelevel" %% "cats-effect" % CatsEffectVersion,
  
  // HTTP client for downloading
  "org.http4s" %% "http4s-ember-client" % "0.23.23",
  "org.http4s" %% "http4s-circe" % "0.23.23",
  
  // File I/O
  "co.fs2" %% "fs2-io" % "3.9.3",
  
  // Logging
  "ch.qos.logback" % "logback-classic" % "1.4.11",
  "org.typelevel" %% "log4cats-slf4j" % "2.6.0",
  
  // Testing
  "org.scalatest" %% "scalatest" % "3.2.17" % Test,
  "org.typelevel" %% "cats-effect-testing-scalatest" % "1.5.0" % Test
)

scalacOptions ++= Seq(
  "-deprecation",
  "-feature",
  "-unchecked",
  "-Xfatal-warnings"
)

assembly / mainClass := Some("Main")
assembly / assemblyJarName := "pkgman.jar"

fork := true

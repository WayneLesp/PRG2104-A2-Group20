ThisBuild / scalaVersion := "3.3.4"

lazy val root = (project in file("."))
  .settings(
    name := "PRG2104-A2",
    scalacOptions ++= Seq("-Wunused:all", "-deprecation", "-feature"),
    libraryDependencies += "org.scalameta" %% "munit" % "1.0.0" % Test,
    // ai-assisted: #N (B)
    // Two @main entry points exist (a2.analyse, a2.analyseStream): pin `sbt run` to the
    // List-based report so `sbt "run <file>"` never stops to ask which one to start.
    Compile / run / mainClass := Some("a2.analyse")
  )

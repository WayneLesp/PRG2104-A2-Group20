ThisBuild / scalaVersion := "3.3.4"

lazy val root = (project in file("."))
  .settings(
    name := "PRG2104-A2",
    scalacOptions ++= Seq("-Wunused:all", "-deprecation", "-feature"),
    libraryDependencies += "org.scalameta" %% "munit" % "1.0.0" % Test,
    // ai-assisted: #11 (B)
    // Two @main entry points exist (a2.analyse, a2.analyseStream): pin `sbt run` to the
    // List-based report so `sbt "run <file>"` never stops to ask which one to start.
    Compile / run / mainClass := Some("a2.analyse")
  )

// ai-assisted: #11 (B)
// D3 small-heap runs. Each alias forks a separate JVM with -Xmx64m (a plain `run` shares
// sbt's own JVM, where -Xmx cannot be applied) and takes the CSV path as its argument:
//   sbt "streamSmallHeap data/dataset.csv"   single-pass Iterator + foldLeft version
//   sbt "listSmallHeap data/dataset.csv"     List-based version, for comparison
// Normal `sbt run` is unaffected: forking is only switched on inside these aliases.
addCommandAlias(
  "streamSmallHeap",
  "; set Compile / run / fork := true ; set Compile / run / javaOptions += \"-Xmx64m\" ; set Compile / run / outputStrategy := Some(StdoutOutput) ; runMain a2.analyseStream"
)
addCommandAlias(
  "listSmallHeap",
  "; set Compile / run / fork := true ; set Compile / run / javaOptions += \"-Xmx64m\" ; set Compile / run / outputStrategy := Some(StdoutOutput) ; runMain a2.analyse"
)

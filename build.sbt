ThisBuild / scalaVersion := "3.3.4"

// ai-assisted: #11 (B)
// D3 small-heap runs: each task starts its own JVM with -Xmx64m and takes the CSV path:
//   sbt "streamSmallHeap data/dataset.csv"   single-pass Iterator + foldLeft version
//   sbt "listSmallHeap data/dataset.csv"     List-based version, for comparison
// The fork and -Xmx64m live only inside these two tasks, so they never change `run`,
// not even in an interactive sbt shell (a plain `run` shares sbt's JVM, where -Xmx
// cannot be applied).
lazy val streamSmallHeap = inputKey[Unit]("Run a2.analyseStream in a forked JVM with -Xmx64m")
lazy val listSmallHeap = inputKey[Unit]("Run a2.analyse in a forked JVM with -Xmx64m")

def smallHeapRun(mainClassName: String) = Def.inputTask {
  val args = Def.spaceDelimited("<csv file>").parsed
  val forkOptions = ForkOptions()
    .withRunJVMOptions(Vector("-Xmx64m", "-Dstdout.encoding=UTF-8"))
    .withWorkingDirectory(baseDirectory.value)
    .withOutputStrategy(OutputStrategy.StdoutOutput)
  new ForkRun(forkOptions)
    .run(mainClassName, (Compile / fullClasspath).value.files, args, streams.value.log)
    .failed
    .foreach(e => sys.error(e.getMessage))
}

lazy val root = (project in file("."))
  .settings(
    name := "PRG2104-A2",
    scalacOptions ++= Seq("-Wunused:all", "-deprecation", "-feature"),
    libraryDependencies += "org.scalameta" %% "munit" % "1.0.0" % Test,
    // ai-assisted: #11 (B)
    // Two @main entry points exist (a2.analyse, a2.analyseStream): pin `sbt run` to the
    // List-based report so `sbt "run <file>"` never stops to ask which one to start.
    Compile / run / mainClass := Some("a2.analyse"),
    streamSmallHeap := smallHeapRun("a2.analyseStream").evaluated,
    listSmallHeap := smallHeapRun("a2.analyse").evaluated
  )

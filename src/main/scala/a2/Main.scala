package a2

import a2.analysis.AnalysisRegistry
import a2.io.OrderLoader
import a2.report.ReportFormatter

/** Entry point: `sbt "run <file>"`; with no argument reads `data/dataset.csv`.
  *
  * Prints ONLY the five fixed report sections to standard output (Section 1.4);
  * operational diagnostics are written to standard error.
  */
private val NanosPerMilli = 1_000_000L

@main def analyse(args: String*): Unit =
  val path = args.headOption.getOrElse("data/dataset.csv")
  Console.err.println(s"Reading $path")
  val start = System.nanoTime()
  OrderLoader.load(path) match
    case Left(errorMsg) =>
      Console.err.println(s"Error: $errorMsg")
      System.exit(1)
    case Right(loadResult) =>
      val results = AnalysisRegistry.all.map(analysis => analysis.name -> analysis.run(loadResult.rows))
      println(ReportFormatter.formatReport(loadResult.quality, results))
      val end = System.nanoTime()
      Console.err.println(s"List time: ${(end - start) / NanosPerMilli} ms")

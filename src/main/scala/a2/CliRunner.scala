package a2

import a2.model.*
import a2.report.ReportFormatter

/** Shared CLI orchestration for path resolution, timing, error reporting, and report output.
  *
  * Keeps `Main` and `StreamMain` free of duplicated argument parsing, timing,
  * and `System.exit` error-handling logic.
  */
object CliRunner:

  private val DefaultPath   = "data/dataset.csv"
  private val NanosPerMilli = 1_000_000L

  /** Runs a report pipeline from CLI arguments, printing the formatted report to stdout
    * and operational diagnostics (input path, elapsed time, or errors) to stderr.
    *
    * @param args    command-line arguments; uses the first element or `data/dataset.csv`
    * @param label   human-readable pipeline label for timing output (e.g. `"List"`, `"Stream"`)
    * @param execute pipeline function mapping a CSV path to quality counts and ordered sections
    */
  def run(
    args: Seq[String],
    label: String
  )(execute: String => Either[ParseError, (DataQuality, Seq[(String, AnalysisOutput)])]): Unit =
    val path = args.headOption.getOrElse(DefaultPath)
    Console.err.println(s"Reading $path")
    val start = System.nanoTime()
    execute(path) match
      case Left(error) =>
        Console.err.println(s"Error: ${error.message}")
        System.exit(1)
      case Right((quality, sections)) =>
        println(ReportFormatter.formatReport(quality, sections))
        val end = System.nanoTime()
        Console.err.println(s"$label time: ${(end - start) / NanosPerMilli} ms")

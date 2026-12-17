package a2

import a2.analysis.*
import a2.io.OrderLoader
import a2.report.ReportFormatter

/** streaming version of main, reads the csv once and only keeps the totals.
  *
  * prints data quality, Q1 and Q2.
  */
private val NanosPerMilli = 1_000_000L

@main def analyseStream(args: String*): Unit = // ai-assisted: #11 (B)
  val path = if args.nonEmpty then args(0) else "data/dataset.csv"
  Console.err.println("Reading " + path)
  val start = System.nanoTime()

  val loaded = OrderLoader.withRowIterator(path) { rows =>
    rows.foldLeft(StreamState.empty)(StreamState.step)
  }

  loaded match
    case Left(msg) =>
      Console.err.println("Error: " + msg)
      System.exit(1)
    case Right(state) =>
      val q1 = TopNAnalysis.fromTotals(state.restaurantTotals)
      val q2 = ShareAnalysis.fromTotals(state.cuisineTotals)
      val sections = List(("Q1", q1), ("Q2", q2))
      println(ReportFormatter.formatReport(state.quality, sections))
      val end = System.nanoTime()
      Console.err.println("Stream time: " + (end - start) / NanosPerMilli + " ms")

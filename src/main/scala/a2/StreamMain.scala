package a2

import a2.analysis.*
import a2.io.OrderLoader

/** Streaming entry point (D3): reads the CSV in a single pass via `Iterator` and
  * keeps only per-key running aggregates without materializing a `List[OrderRow]`.
  *
  * Prints `== DATA QUALITY ==` and `== Q1 ==`..`== Q4 ==` to standard output,
  * matching `analyse` byte-for-byte.
  *
  * @param args optional CSV file path (defaults to `data/dataset.csv`)
  */
@main def analyseStream(args: String*): Unit = // ai-assisted: #11 (B)
  CliRunner.run(args, "Stream") { path =>
    OrderLoader
      .withRowIterator(path)(rows => rows.foldLeft(StreamState.empty)(StreamState.step))
      .map { state =>
        val sections = List(
          TopNAnalysis.name          -> TopNAnalysis.fromTotals(state.restaurantTotals),
          ShareAnalysis.name         -> ShareAnalysis.fromTotals(state.cuisineTotals),
          TwoConditionsAnalysis.name -> TwoConditionsAnalysis.fromAggregates(state.restaurantStats),
          PeriodChangeAnalysis.name  -> PeriodChangeAnalysis.fromTotals(state.periodTotals)
        )
        (state.quality, sections)
      }
  }

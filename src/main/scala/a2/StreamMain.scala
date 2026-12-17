package a2

import a2.analysis.*
import a2.io.OrderLoader

/** Streaming entry point (D3): reads the CSV in a single pass via `Iterator`,
  * accumulating per-key running aggregates and compact 64-bit row fingerprints
  * for duplicate detection without materializing a `List[OrderRow]` or retaining
  * raw record text.
  *
  * Executes every analysis in `AnalysisRegistry.all` polymorphically and prints
  * `== DATA QUALITY ==` and `== Q1 ==`..`== Q4 ==` to standard output, matching
  * `analyse` byte-for-byte.
  *
  * @param args optional CSV file path (defaults to `data/dataset.csv`)
  */
@main def analyseStream(args: String*): Unit = // ai-assisted: #11 (B)
  CliRunner.run(args, "Stream") { path =>
    OrderLoader
      .withRowIterator(path)(rows => rows.foldLeft(StreamState.empty)(StreamState.step))
      .map { state =>
        val sections = AnalysisRegistry.all.map(analysis => analysis.name -> analysis.runStream(state))
        (state.quality, sections)
      }
  }

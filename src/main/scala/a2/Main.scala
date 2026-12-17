package a2

import a2.analysis.AnalysisRegistry
import a2.io.OrderLoader

/** Entry point: `sbt "run <file>"`; with no argument reads `data/dataset.csv`.
  *
  * Loads all accepted rows into a `List`, runs every registered analysis in
  * `AnalysisRegistry.all` polymorphically, and prints ONLY the five fixed
  * report sections to standard output (Section 1.4).
  *
  * @param args optional CSV file path (defaults to `data/dataset.csv`)
  */
@main def analyse(args: String*): Unit =
  CliRunner.run(args, "List") { path =>
    OrderLoader.load(path).map { loadResult =>
      val results = AnalysisRegistry.all.map(analysis => analysis.name -> analysis.run(loadResult.rows))
      (loadResult.quality, results)
    }
  }

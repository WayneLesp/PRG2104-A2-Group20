# Design — PRG2104 Assignment 2 (Group 20)

Date: 2026-12-10
Dataset: #4 — NYC Restaurants (Food Ordering & Delivery, `data/dataset.csv`)
Group Parameters (G = 20): `N = 3`, `AGG = percentage share of grand total`, `P = 20`, `Q4 = change`
Distinction Challenge: **D3 — Single-Pass Streaming**

## 1. Layered Package Structure
One-way dependencies keep responsibilities isolated and prevent layer leaks:

- `a2.model` — Pure immutable domain types (`OrderRow`, `ParseError` ADT covering file, header, and row errors, `DataQuality`, `OutputField` ADT, open `AnalysisOutput` trait) and the `Analysis[+R]` trait. Imports no other `a2` packages.
- `a2.io` — RFC 4180 CSV reader/parser (`CsvParser`, `OrderLoader`) using `scala.io.Source` wrapped in `scala.util.Using`. Returns `Either[ParseError, ...]` for file/header errors and `Either[ParseError.RowError, OrderRow]` per row. Imports `a2.model`.
- `a2.analysis` — Q1–Q4 `Analysis` implementations, reusable generic helpers (`Stats`), and the D3 single-pass streaming engine (`StreamableAnalysis`, `StreamState`). Imports `a2.model` only (never `a2.io` or `a2.report`).
- `a2.report` — Pure formatting for `== DATA QUALITY ==` and analysis sections (2 dp numbers, `"n/a"` labels, `|` separators), rendering plain `OutputField` rows from `AnalysisOutput.outputRows`. Imports `a2.model`.
- `a2.Main`, `a2.StreamMain`, `a2.CliRunner` — Thin entrypoints sharing `CliRunner` for path resolution, timing, error reporting, and report output.

## 2. Core Data Model & `ParseError` ADT (`a2.model`)
```scala
final case class OrderRow(
  orderId: String,
  customerId: String,
  restaurantName: String,
  cuisineType: String,
  costOfTheOrder: Double,
  dayOfTheWeek: String,
  rating: String,
  foodPreparationTime: String,
  deliveryTime: Double
)

sealed trait ParseError:
  def message: String

object ParseError:
  final case class FileError(path: String, reason: String)          extends ParseError
  final case class MissingHeaderColumns(missing: List[String])      extends ParseError

  sealed trait RowError extends ParseError:
    def lineNumber: Int

  final case class WrongColumnCount(lineNumber: Int, expected: Int, actual: Int) extends RowError
  final case class MissingField(lineNumber: Int, column: String)                 extends RowError
  final case class BadNumber(lineNumber: Int, column: String, raw: String)       extends RowError
  final case class DuplicateRow(lineNumber: Int)                                 extends RowError
```
Columns not named in `submission.json` (e.g. `rating`, which contains `"Not given"`) are retained as raw text and not parsed as numbers, matching the specification.

## 3. Polymorphism & Generic Helpers
- **Subtype polymorphism & covariance:**
  `trait Analysis[+R]` defines `val name: String` and `def run(rows: Seq[OrderRow]): R`, and `trait StreamableAnalysis[+R <: AnalysisOutput] extends Analysis[R]` adds `runStream(state: StreamState): R`. Each of Q1–Q4 produces a specific subtype of the open `trait AnalysisOutput` (returning plain typed values via `outputRows: List[List[OutputField]]`, keeping all string formatting in `a2.report`), so `AnalysisRegistry.all: List[StreamableAnalysis[AnalysisOutput]]` (also a `List[Analysis[AnalysisOutput]]`) lets `Main` and `StreamMain` run all analyses polymorphically. Because `AnalysisOutput` is open, a fifth `Analysis[AnalysisOutput]` with any custom output shape works with `ReportFormatter` without editing `AnalysisOutput` or `ReportFormatter`; adding it directly to `AnalysisRegistry.all` also requires implementing `StreamableAnalysis.runStream` (and extending `StreamState` if it needs new single-pass aggregates).
- **Parametric polymorphism:**
  `a2.analysis.Stats` provides reusable generic helpers with context bounds—`topN[A, K: Ordering](xs: Seq[A], n: Int)(key: A => K): Seq[A]`, `sumBy[A, K](xs: Seq[A])(key: A => K)(value: A => Double): Map[K, Double]`, `round2dp(value: Double): BigDecimal`, and `PercentScale` shared across Q1–Q4, plus `meanBy[A](xs: Seq[A])(f: A => Double): Double` used by Q3.

## 4. Analytical Questions (Group 20)
- **Q1 (Top-3):** Group by `restaurant_name`, sum `cost_of_the_order`, top 3 descending (ties at 2 dp by name ascending).
- **Q2 (Share):** Group by `cuisine_type`, compute `groupSum / totalSum * 100`, ordered by cuisine name ascending.
- **Q3 (Top 20% + threshold):** Per `restaurant_name`, compute `a1 = mean(cost_of_the_order)` and `a2 = mean(delivery_time)`; take top `ceil(0.20 * count)` by `a1` descending (ties at 2 dp by name), keep those with `a2 < mean(a2 across all entities)`.
- **Q4 (Change):** Sum `cost_of_the_order` per `day_of_the_week` (sorted as text: `Weekday`, `Weekend`) and report percentage change from the previous period.

## 5. Distinction Challenge — D3 (Single-Pass Streaming)
We implemented a streaming entrypoint (`a2.StreamMain`) that reads `data/dataset.csv` lazily via `Iterator` inside `Using` without calling `.toList`. A single `foldLeft` over an immutable accumulator (`StreamState`) tracks data-quality counts and per-key running aggregates for all four analyses (`Q1`–`Q4`) simultaneously, and executes `AnalysisRegistry.all` polymorphically via `StreamableAnalysis.runStream`. Runtime benchmarks and `-Xmx64m` heap tests against the `List`-based pipeline are documented in `docs/distinction.md`.

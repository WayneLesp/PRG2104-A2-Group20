package a2.model

/** Polymorphic contract for an analytical question over accepted order rows.
  *
  * @tparam R covariant result type produced by this analysis
  */
trait Analysis[+R]:
  /** Section header name without `==` delimiters (e.g. `"Q1"`). */
  val name: String

  /** Executes this analysis on the given sequence of accepted rows.
    *
    * @param rows accepted order records
    * @return computed analysis result
    */
  def run(rows: Seq[OrderRow]): R

/** Typed cell value for tabular analysis outputs, formatted by `a2.report`. */
enum OutputField:
  /** Plain text cell value rendered as-is. */
  case Text(value: String)
  /** Whole-number integer cell value (e.g. rank position). */
  case Whole(value: Int)
  /** Floating-point cell value formatted to 2 decimal places by `a2.report`. */
  case Decimal(value: Double)
  /** Absent or undefined numeric cell rendered as `"n/a"` by `a2.report`. */
  case Missing

/** Open contract for structured analysis outputs returning plain tabular values.
  *
  * Leaving this trait unsealed allows a new [[Analysis]] with a custom output shape
  * to be added and formatted without modifying [[AnalysisOutput]] or `ReportFormatter`
  * (registering it in `AnalysisRegistry.all` also requires implementing
  * `StreamableAnalysis` and any new `StreamState` aggregates it depends on).
  * All string formatting (`|` separators, 2 dp rounding, `"n/a"` labels) lives
  * exclusively in `a2.report`.
  */
trait AnalysisOutput:
  /** Returns each output row as plain typed [[OutputField]] values in display order. */
  def outputRows: List[List[OutputField]]

/** Built-in output row and container types for Q1–Q4 analytical question formats. */
object AnalysisOutput:
  /** Single entry in a Q1 Top-N ranking (`rank`, `name`, `value`).
    *
    * @param rank  1-based rank position
    * @param name  entity name
    * @param value aggregated metric value
    */
  final case class RankedRow(rank: Int, name: String, value: Double)

  /** Result for Q1 Top-N ranking.
    *
    * @param rows ranked rows in display order
    */
  final case class TopNResult(rows: List[RankedRow]) extends AnalysisOutput:
    override def outputRows: List[List[OutputField]] =
      rows.map(r => List(OutputField.Whole(r.rank), OutputField.Text(r.name), OutputField.Decimal(r.value)))

  /** Single entry in a Q2 group aggregate (`key`, `value`).
    *
    * @param key   group label
    * @param value aggregated group value or percentage share
    */
  final case class GroupValueRow(key: String, value: Double)

  /** Result for Q2 group aggregate.
    *
    * @param rows group entries sorted by key ascending
    */
  final case class GroupAggregateResult(rows: List[GroupValueRow]) extends AnalysisOutput:
    override def outputRows: List[List[OutputField]] =
      rows.map(r => List(OutputField.Text(r.key), OutputField.Decimal(r.value)))

  /** Single entry in a Q3 two-condition query (`name`, `a1`, `a2`).
    *
    * @param name entity name
    * @param a1   first attribute value
    * @param a2   second attribute value
    */
  final case class TwoConditionRow(name: String, a1: Double, a2: Double)

  /** Result for Q3 two-condition query.
    *
    * @param rows qualifying entities in Q3 order
    */
  final case class TwoConditionsResult(rows: List[TwoConditionRow]) extends AnalysisOutput:
    override def outputRows: List[List[OutputField]] =
      rows.map(r => List(OutputField.Text(r.name), OutputField.Decimal(r.a1), OutputField.Decimal(r.a2)))

  /** Single entry in a Q4 period-over-period change query (`period`, `changePercent`).
    *
    * @param period        period label
    * @param changePercent percentage change from previous period, or `None` when undefined
    */
  final case class PeriodChangeRow(period: String, changePercent: Option[Double])

  /** Result for Q4 period-over-period change query.
    *
    * @param rows period change rows in sorted period order
    */
  final case class PeriodChangeResult(rows: List[PeriodChangeRow]) extends AnalysisOutput:
    override def outputRows: List[List[OutputField]] =
      rows.map(r =>
        List(
          OutputField.Text(r.period),
          r.changePercent.fold[OutputField](OutputField.Missing)(OutputField.Decimal.apply)
        )
      )

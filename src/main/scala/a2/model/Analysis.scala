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

/** Open contract for structured analysis outputs that can render their own report lines.
  *
  * Leaving this trait unsealed allows a new analysis with a new output shape to be added
  * in a single new file and registered in `AnalysisRegistry.all` without modifying
  * [[AnalysisOutput]] or `ReportFormatter`.
  */
trait AnalysisOutput:
  /** Renders the body lines for this analysis section (excluding the `== NAME ==` header).
    *
    * @param formatNumber formatter for floating-point values (2 dp, `Locale.ROOT`)
    * @return pipe-delimited output lines in display order
    */
  def formatLines(formatNumber: Double => String): List[String]

/** Built-in output row and container types for Q1–Q4 analytical question formats. */
object AnalysisOutput:
  /** Single entry in a Q1 Top-N ranking (`rank|name|value`).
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
    override def formatLines(formatNumber: Double => String): List[String] =
      rows.map(r => s"${r.rank}|${r.name}|${formatNumber(r.value)}")

  /** Single entry in a Q2 group aggregate (`key|value`).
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
    override def formatLines(formatNumber: Double => String): List[String] =
      rows.map(r => s"${r.key}|${formatNumber(r.value)}")

  /** Single entry in a Q3 two-condition query (`name|a1|a2`).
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
    override def formatLines(formatNumber: Double => String): List[String] =
      rows.map(r => s"${r.name}|${formatNumber(r.a1)}|${formatNumber(r.a2)}")

  /** Single entry in a Q4 period-over-period change query (`period|change%`).
    *
    * @param period        period label
    * @param changePercent percentage change from previous period, or `None` for `"n/a"`
    */
  final case class PeriodChangeRow(period: String, changePercent: Option[Double])

  /** Result for Q4 period-over-period change query.
    *
    * @param rows period change rows in sorted period order
    */
  final case class PeriodChangeResult(rows: List[PeriodChangeRow]) extends AnalysisOutput:
    override def formatLines(formatNumber: Double => String): List[String] =
      rows.map(r => s"${r.period}|${r.changePercent.fold("n/a")(formatNumber)}")

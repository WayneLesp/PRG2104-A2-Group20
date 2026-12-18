package a2.analysis

import a2.model.*
import a2.model.AnalysisOutput.*

/** Finds the percentage change in revenue between periods. */
object PeriodChangeAnalysis extends StreamableAnalysis[PeriodChangeResult]:

  override val name = "Q4"

  /** Calculates the percentage change in revenue between periods.
    *
    * @param rows accepted order rows from the loader
    * @return the percentage change for each period
    */
  override def run(rows: Seq[OrderRow]): PeriodChangeResult = // ai-assisted: #9 (D)
    val totals = Stats.sumBy(rows)(_.dayOfTheWeek)(_.costOfTheOrder)
    fromTotals(totals)

  /** Computes this question from the single-pass aggregates in [[StreamState]].
    *
    * @param state aggregates after the whole file has been folded
    * @return the same result as [[run]] on the accepted rows
    */
  override def runStream(state: StreamState): PeriodChangeResult =
    fromTotals(state.periodTotals)

  /** Calculates the percentage change between consecutive periods from precomputed totals.
    *
    * @param totals total revenue per period
    * @return the percentage change for each period after the first
    */
  def fromTotals(totals: Map[String, Double]): PeriodChangeResult =
    val sorted = totals.toList.sortBy(_._1)

    val result = sorted.zip(sorted.drop(1)).map { // ai-assisted: #10 (R)
      case ((_, prevTotal), (name, total)) =>
        val change =
          if prevTotal == 0 then None
          else Some((total - prevTotal) / prevTotal * Stats.PercentScale)
        PeriodChangeRow(name, change)
    }

    PeriodChangeResult(result)

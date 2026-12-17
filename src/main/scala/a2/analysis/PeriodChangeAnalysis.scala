package a2.analysis

import a2.model.*
import a2.model.AnalysisOutput.*

/** Finds the percentage change in revenue between periods. */
object PeriodChangeAnalysis extends Analysis[PeriodChangeResult]:

  private val PercentScale = 100.0
  override val name = "Q4"

  /** Calculates the percentage change in revenue between periods.
    *
    * @param rows the list of order rows
    * @return the percentage change for each period
    */
  override def run(rows: Seq[OrderRow]): PeriodChangeResult = // ai-assisted: #9 (D)

    val totals = rows.groupMapReduce(x => x.dayOfTheWeek)(x => x.costOfTheOrder)((a, b) => a + b)

    val sorted = totals.toList.sortBy(_._1)

    val result = sorted.zip(sorted.drop(1)).map { // ai-assisted: #10 (R)
      case ((_, prevTotal), (name, total)) =>
        val change =
          if prevTotal == 0 then None
          else Some((total - prevTotal) / prevTotal * PercentScale)
        PeriodChangeRow(name, change)
    }.toList

    PeriodChangeResult(result)

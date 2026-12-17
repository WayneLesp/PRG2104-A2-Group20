package a2.analysis

import a2.model.*
import a2.model.AnalysisOutput.*

/** find the top 3 restaurants based on their total revenue. */
object TopNAnalysis extends Analysis[TopNResult]: // ai-assisted: #8 (R)

  private val TopN = 3

  override val name = "Q1"

  /** calculates the total revenue for each restaurant and returns the top 3.
    *
    * @param rows the list of order rows
    * @return the top 3 restaurants ranked by revenue
    */
  override def run(rows: Seq[OrderRow]): TopNResult =

    val totals = rows.groupMapReduce(_.restaurantName)(_.costOfTheOrder)(_ + _)

    fromTotals(totals)

  /** ranks restaurants by revenue totals and returns the top 3.
    *
    * @param totals total revenue per restaurant
    * @return the top 3 restaurants ranked by revenue
    */
  def fromTotals(totals: Map[String, Double]): TopNResult =

    val topRows = Stats.topN(totals.toList, TopN) {
      case (name, total) => (-BigDecimal(total).setScale(2, BigDecimal.RoundingMode.HALF_UP), name) // ai-assisted: #10 (R)
    }

    val result = topRows.zipWithIndex.map {
      case ((name, total), i) =>
        RankedRow(i + 1, name, total)
    }.toList

    TopNResult(result)

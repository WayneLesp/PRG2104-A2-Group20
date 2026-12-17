// ai-assisted: #3 (E)

package a2.analysis

import a2.model.*
import a2.model.AnalysisOutput.*

/** Q2: each cuisine's percentage share of total revenue.
  *
  * Revenue is the sum of `cost_of_the_order`. Each cuisine's share is its
  * revenue divided by total revenue, multiplied by 100.
  */
object ShareAnalysis extends StreamableAnalysis[GroupAggregateResult]:

  override val name: String = "Q2"

  // ai-assisted: #4 (R)
  /** Calculates the revenue share of every cuisine in the accepted rows.
    *
    * If there are no rows, or the total revenue is 0, the result is empty.
    *
    * @param rows accepted order rows from the loader
    * @return one [[GroupValueRow]] per cuisine, sorted by cuisine name ascending
    */
  override def run(rows: Seq[OrderRow]): GroupAggregateResult =
    val totalsByCuisine = Stats.sumBy(rows)(_.cuisineType)(_.costOfTheOrder)
    fromTotals(totalsByCuisine)

  override def runStream(state: StreamState): GroupAggregateResult =
    fromTotals(state.cuisineTotals)

  /** Calculates the revenue share of every cuisine from precomputed totals.
    *
    * If the map is empty, or the total revenue is 0, the result is empty.
    *
    * @param totalsByCuisine total revenue per cuisine
    * @return one [[GroupValueRow]] per cuisine, sorted by cuisine name ascending
    */
  def fromTotals(totalsByCuisine: Map[String, Double]): GroupAggregateResult =
    val total = totalsByCuisine.values.sum
    val revenue =
      if total == 0.0 then Nil
      else
        totalsByCuisine.toList
          .sortBy(_._1)
          .map { case (cuisine, money) =>
            GroupValueRow(cuisine, money / total * Stats.PercentScale)
          }
    GroupAggregateResult(revenue)

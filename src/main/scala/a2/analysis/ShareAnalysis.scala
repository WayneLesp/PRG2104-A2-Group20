// ai-assisted: #3 (E)

package a2.analysis
import a2.model.*
import a2.model.AnalysisOutput.*

/** Q2: each cuisine's percentage share of total revenue.
  *
  * Revenue is the sum of costOfTheOrder. Each cuisine's share is its revenue
  * divide, by all the cuisine's revenue, times 100.
  */
object ShareAnalysis extends Analysis[GroupAggregateResult]:

    override val name: String = "Q2"
    private val PercentScale = 100.0

    // ai-assisted: #4 (R)

    /** Calculate the revenue share of every cuisine in the accepted rows.
    *
    * If there is no rows, or the total revenue is 0, then the result is empty.
    *
    * @param rows accepted order rows from the loader
    * @return one GroupValueRow(cuisine, share) per cuisine, sorted by cuisine
    *         name ascending, wrapped in a GroupAggregateResult
    */
    override def run(rows: Seq[OrderRow]): GroupAggregateResult = {
        val totalsByCuisine: Map[String, Double] =
            rows
            .groupMapReduce(_.cuisineType)(_.costOfTheOrder)(_ + _)

        fromTotals(totalsByCuisine)
    }

    /** Calculate the revenue share of every cuisine from precomputed totals.
    *
    * If the map is empty, or the total revenue is 0, then the result is empty.
    *
    * @param totalsByCuisine total revenue per cuisine
    * @return one GroupValueRow(cuisine, share) per cuisine, sorted by cuisine
    *         name ascending, wrapped in a GroupAggregateResult
    */
    def fromTotals(totalsByCuisine: Map[String, Double]): GroupAggregateResult = {
        // sum the total
        val total = totalsByCuisine.values.sum

        // fallback for dividing by zero
        val revenue: List[GroupValueRow] = if (total == 0.0) {
            List()
        } else {
            val asList = totalsByCuisine.toList
            val sorted = asList.sortBy((pair) => pair._1)
            sorted.map((item) => {
            val name = item._1
            val money = item._2
            val pct = money / total * PercentScale
            GroupValueRow(name, pct)
            })
        }

        GroupAggregateResult(revenue)
    }
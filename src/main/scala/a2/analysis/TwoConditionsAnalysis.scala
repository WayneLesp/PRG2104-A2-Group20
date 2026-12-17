package a2.analysis

import a2.model.*
import a2.model.AnalysisOutput.*

// ai-assisted: #6 (E)

/** finds expensive restaurants that deliver faster than average. */
object TwoConditionsAnalysis extends Analysis[TwoConditionsResult]: // ai-assisted: #7 (R)

  override val name: String = "Q3"
  private val PercentileCut = 20
  private val PercentScale = 100

  /** returns top 20% expensive restaurants that deliver faster than average.
    *
    * @param rows accepted order rows from the loader
    * @return matching restaurants wrapped in TwoConditionsResult
    */
  override def run(rows: Seq[OrderRow]): TwoConditionsResult =
    if rows.isEmpty then TwoConditionsResult(List.empty)
    else 
      // group orders by restaurant name
      val grouped = rows.groupBy(_.restaurantName).toList

      // get a1 and a2 for each restaurant using meanBy
      // a1 = average cost of the restaurant's orders
      // a2 = average delivery time of the restaurant's orders
      val perRestaurant: List[TwoConditionRow] = grouped.map { case (restName, restRows) =>
        val a1 = Stats.meanBy(restRows)(_.costOfTheOrder)
        val a2 = Stats.meanBy(restRows)(_.deliveryTime)
        TwoConditionRow(restName, a1, a2)
      }

      // round up 20% of restaurants
      val numRest = perRestaurant.size
      val k = (numRest * PercentileCut + PercentScale - 1) / PercentScale

      // sort a1 (descending) and name (ascending), then take k
      // k = 20% of the restaurants, rounded up
      val topRows = Stats.topN(perRestaurant, k) { r =>
        val roundedA1 = BigDecimal(r.a1).setScale(2, BigDecimal.RoundingMode.HALF_UP)
        (-roundedA1, r.name)
      }

      // average a2 across all restaurants and keep faster ones
      val threshold = Stats.meanBy(perRestaurant)(_.a2)
      val filtered = topRows.filter(r => r.a2 < threshold).toList

      TwoConditionsResult(filtered)

package a2.analysis

import a2.model.*
import a2.model.AnalysisOutput.*

// ai-assisted: #6 (E)

/** finds expensive restaurants that deliver faster than average. */
object TwoConditionsAnalysis extends StreamableAnalysis[TwoConditionsResult]: // ai-assisted: #7 (R)

  override val name: String = "Q3"
  private val PercentileCut = 20

  /** returns top 20% expensive restaurants that deliver faster than average.
    *
    * @param rows accepted order rows from the loader
    * @return matching restaurants wrapped in TwoConditionsResult
    */
  override def run(rows: Seq[OrderRow]): TwoConditionsResult =
    // single pass over rows to accumulate (costSum, deliverySum, count) per restaurant
    val statsByRestaurant = rows.groupMapReduce(_.restaurantName)(r => (r.costOfTheOrder, r.deliveryTime, 1)) {
      case ((c1, d1, n1), (c2, d2, n2)) => (c1 + c2, d1 + d2, n1 + n2)
    }
    fromAggregates(statsByRestaurant)

  override def runStream(state: StreamState): TwoConditionsResult =
    fromAggregates(state.restaurantStats)

  /** Computes Q3 from pre-accumulated `(costSum, deliverySum, count)` per restaurant.
    *
    * @param statsByRestaurant per-restaurant `(costSum, deliverySum, count)` totals
    * @return matching restaurants wrapped in [[TwoConditionsResult]]
    */
  def fromAggregates(statsByRestaurant: Map[String, (Double, Double, Int)]): TwoConditionsResult =
    if statsByRestaurant.isEmpty then TwoConditionsResult(List.empty)
    else
      val perRestaurant: List[TwoConditionRow] = statsByRestaurant.map {
        case (restName, (costSum, deliverySum, count)) =>
          TwoConditionRow(restName, costSum / count, deliverySum / count)
      }.toList

      // round up 20% of restaurants
      val numRest = perRestaurant.size
      val denom   = Stats.PercentScale.toInt
      val k       = (numRest * PercentileCut + denom - 1) / denom

      // sort a1 (descending, rounded to 2 dp) and name (ascending), then take k
      val topRows = Stats.topN(perRestaurant, k) { r =>
        (-Stats.round2dp(r.a1), r.name)
      }

      // average a2 across all restaurants and keep faster ones
      val threshold = Stats.meanBy(perRestaurant)(_.a2)
      val filtered = topRows.filter(r => r.a2 < threshold).toList

      TwoConditionsResult(filtered)

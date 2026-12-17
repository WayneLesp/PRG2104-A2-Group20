package a2.analysis

import a2.model.*

/** Analysis that can compute its result directly from a single-pass [[StreamState]].
  *
  * Allows [[AnalysisRegistry.all]] to be executed polymorphically by both the
  * `List`-based (`a2.analyse`) and streaming (`a2.analyseStream`) entry points.
  *
  * @tparam R covariant result type produced by this analysis
  */
trait StreamableAnalysis[+R <: AnalysisOutput] extends Analysis[R]:
  /** Computes this analysis result from pre-accumulated streaming aggregates.
    *
    * @param state immutable single-pass aggregates accumulated by [[StreamState.step]]
    * @return computed analysis result
    */
  def runStream(state: StreamState): R

/** Running immutable state for single-pass streaming analysis of Q1–Q4.
  *
  * @param quality         data-quality counts so far
  * @param restaurantStats `(costSum, deliverySum, count)` per restaurant (feeds Q1 and Q3)
  * @param cuisineTotals   revenue per cuisine so far (feeds Q2)
  * @param periodTotals    revenue per period (`day_of_the_week`) so far (feeds Q4)
  */
final case class StreamState(
  quality: DataQuality,
  restaurantStats: Map[String, (Double, Double, Int)],
  cuisineTotals: Map[String, Double],
  periodTotals: Map[String, Double]
):
  /** Total revenue per restaurant derived from [[restaurantStats]] for Q1. */
  def restaurantTotals: Map[String, Double] =
    restaurantStats.view.mapValues(_._1).toMap

/** Initial value and step function for [[StreamState]]. */
object StreamState:
  /** Starting state before any row is read. */
  val empty: StreamState = StreamState(
    quality = DataQuality.empty,
    restaurantStats = Map.empty,
    cuisineTotals = Map.empty,
    periodTotals = Map.empty
  )

  private def addTo(totals: Map[String, Double], key: String, amount: Double): Map[String, Double] =
    totals.updated(key, totals.getOrElse(key, 0.0) + amount)

  private def addRestaurant(
    stats: Map[String, (Double, Double, Int)],
    name: String,
    cost: Double,
    deliveryTime: Double
  ): Map[String, (Double, Double, Int)] =
    val (c, d, n) = stats.getOrElse(name, (0.0, 0.0, 0))
    stats.updated(name, (c + cost, d + deliveryTime, n + 1))

  /** Returns the next state after one loader result.
    *
    * @param state the state so far
    * @param item  rejected error (`Left`) or accepted row (`Right`)
    * @return the updated [[StreamState]]
    */
  def step(state: StreamState, item: Either[ParseError.RowError, OrderRow]): StreamState =
    item match
      case Left(err) =>
        state.copy(quality = state.quality.recordError(err))
      case Right(row) =>
        state.copy(
          quality = state.quality.recordAccepted,
          restaurantStats = addRestaurant(state.restaurantStats, row.restaurantName, row.costOfTheOrder, row.deliveryTime),
          cuisineTotals = addTo(state.cuisineTotals, row.cuisineType, row.costOfTheOrder),
          periodTotals = addTo(state.periodTotals, row.dayOfTheWeek, row.costOfTheOrder)
        )

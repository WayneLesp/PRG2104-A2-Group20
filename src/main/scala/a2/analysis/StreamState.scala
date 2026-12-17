package a2.analysis

import a2.model.*

/** Running state for single-pass streaming analysis.
  *
  * @param quality          data-quality counts so far
  * @param restaurantTotals revenue per restaurant so far
  * @param cuisineTotals    revenue per cuisine so far
  */
final case class StreamState(
  quality: DataQuality,
  restaurantTotals: Map[String, Double],
  cuisineTotals: Map[String, Double]
)

/** Initial value and step function for [[StreamState]]. */
object StreamState:
  /** Starting state before any row is read. */
  val empty: StreamState = StreamState(
    quality = DataQuality.empty,
    restaurantTotals = Map.empty,
    cuisineTotals = Map.empty
  )

  private def addTo(totals: Map[String, Double], key: String, amount: Double): Map[String, Double] =
    totals.updated(key, totals.getOrElse(key, 0.0) + amount)

  /** Returns the next state after one loader result.
    *
    * @param state the state so far
    * @param item  if the row is rejected (left) or accepted (right)
    * @return return the updated streamstate
    */
  def step(state: StreamState, item: Either[ParseError, OrderRow]): StreamState =
    item match
      case Left(err) =>
        state.copy(quality = state.quality.recordError(err))
      case Right(row) =>
        state.copy(
          quality = state.quality.recordAccepted,
          restaurantTotals = addTo(state.restaurantTotals, row.restaurantName, row.costOfTheOrder),
          cuisineTotals = addTo(state.cuisineTotals, row.cuisineType, row.costOfTheOrder)
        )
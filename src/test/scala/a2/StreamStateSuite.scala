package a2

import a2.analysis.{ShareAnalysis, StreamState, TopNAnalysis}
import a2.io.OrderLoader
import a2.model.*

/** D3 tests for the single-pass StreamState fold. */
class StreamStateSuite extends munit.FunSuite:

  private val CleanSmallPath = "src/test/resources/fixtures/clean_small.csv"
  private val MessySmallPath = "src/test/resources/fixtures/messy_small.csv"
  private val DatasetPath    = "data/dataset.csv"

  private def row(restaurant: String, cuisine: String, cost: Double): OrderRow =
    OrderRow("1", "101", restaurant, cuisine, cost, "Weekday", "5", "20", 15.0)

  private val oneAccepted = StreamState(
    quality = DataQuality.empty.recordAccepted,
    restaurantTotals = Map("A" -> 10.0),
    cuisineTotals = Map("Thai" -> 10.0)
  )

  test("step adds an accepted row's cost to an existing restaurant and cuisine") {
    val next = StreamState.step(oneAccepted, Right(row("A", "Thai", 5.0)))

    assertEquals(next.restaurantTotals, Map("A" -> 15.0)) // 10.0 + 5.0 = 15.0
    assertEquals(next.cuisineTotals, Map("Thai" -> 15.0)) // 10.0 + 5.0 = 15.0
    assertEquals(next.quality.accepted, 2) // started at 1, one more accepted row: 1 + 1 = 2
    assertEquals(next.quality.read, 2) // started at 1, an accepted row is also read: 1 + 1 = 2
  }

  test("step creates a new key for a restaurant it has not seen yet") {
    val next = StreamState.step(oneAccepted, Right(row("B", "Thai", 2.0)))

    // A untouched at 10.0; B was missing so it starts from 0.0: 0.0 + 2.0 = 2.0
    assertEquals(next.restaurantTotals, Map("A" -> 10.0, "B" -> 2.0))
    assertEquals(next.cuisineTotals, Map("Thai" -> 12.0)) // 10.0 + 2.0 = 12.0
  }

  test("step leaves the totals unchanged for a rejected row and counts the error") {
    val next = StreamState.step(oneAccepted, Left(ParseError.BadNumber(2, "cost_of_the_order", "abc")))

    // rejected row has no valid cost, so neither map changes
    assertEquals(next.restaurantTotals, oneAccepted.restaurantTotals)
    assertEquals(next.cuisineTotals, oneAccepted.cuisineTotals)
    assertEquals(next.quality.rejected, 1) // started at 0: 0 + 1 = 1
    assertEquals(next.quality.badNumber, 1) // started at 0, error is BadNumber: 0 + 1 = 1
    assertEquals(next.quality.accepted, 1) // started at 1, a rejected row adds nothing: 1 + 0 = 1
  }

  test("streaming messy_small.csv gives the same Data Quality, Q1 and Q2 as the list version") {
    val loaded = OrderLoader.load(MessySmallPath).fold(err => fail(err), identity)
    val state = OrderLoader
      .withRowIterator(MessySmallPath)(iter => iter.foldLeft(StreamState.empty)(StreamState.step))
      .fold(err => fail(err), identity)

    // stream result must equal the List version: 14 read, 3 accepted, 11 rejected, same Q1 and Q2
    assertEquals(state.quality, loaded.quality)
    assertEquals(TopNAnalysis.fromTotals(state.restaurantTotals), TopNAnalysis.run(loaded.rows))
    assertEquals(ShareAnalysis.fromTotals(state.cuisineTotals), ShareAnalysis.run(loaded.rows))
  }

  test("streaming clean_small.csv matches list version on Data Quality, Q1 tie-break, and Q2 shares") {
    val loaded = OrderLoader.load(CleanSmallPath).fold(err => fail(err), identity)
    val state = OrderLoader
      .withRowIterator(CleanSmallPath)(iter => iter.foldLeft(StreamState.empty)(StreamState.step))
      .fold(err => fail(err), identity)

    // 9 read, 9 accepted, 0 rejected; Q1 top 3 cuts off Zebra Cafe (3-way tie at 30.00 -> Alpha Bistro, Shake Shack, Inc.)
    assertEquals(state.quality, loaded.quality)
    assertEquals(state.quality, DataQuality(read = 9, accepted = 9, rejected = 0, 0, 0, 0, 0))
    val q1 = TopNAnalysis.fromTotals(state.restaurantTotals)
    assertEquals(q1, TopNAnalysis.run(loaded.rows))
    assertEquals(q1.rows.map(_.name), List("Noodle Palace", "Alpha Bistro", "Shake Shack, Inc."))
    // Q2 grand total = 200.00 -> 5 cuisines summing to 100.00%
    assertEquals(ShareAnalysis.fromTotals(state.cuisineTotals), ShareAnalysis.run(loaded.rows))
  }

  test("streaming data/dataset.csv matches list version on Data Quality, Q1, and Q2") {
    val loaded = OrderLoader.load(DatasetPath).fold(err => fail(err), identity)
    val state = OrderLoader
      .withRowIterator(DatasetPath)(iter => iter.foldLeft(StreamState.empty)(StreamState.step))
      .fold(err => fail(err), identity)

    // Full dataset: 1,898 read, 1,898 accepted, 0 rejected; top 3 = Shake Shack, The Meatball Shop, Blue Ribbon Sushi
    assertEquals(state.quality, loaded.quality)
    assertEquals(state.quality.accepted, 1898)
    assertEquals(TopNAnalysis.fromTotals(state.restaurantTotals), TopNAnalysis.run(loaded.rows))
    assertEquals(ShareAnalysis.fromTotals(state.cuisineTotals), ShareAnalysis.run(loaded.rows))
  }

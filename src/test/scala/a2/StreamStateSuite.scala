package a2

import a2.analysis.*
import a2.io.OrderLoader
import a2.model.*

/** D3 tests for the single-pass StreamState fold across Q1–Q4. */
class StreamStateSuite extends munit.FunSuite:

  private val CleanSmallPath = "src/test/resources/fixtures/clean_small.csv"
  private val MessySmallPath = "src/test/resources/fixtures/messy_small.csv"
  private val DatasetPath    = "data/dataset.csv"

  private def row(restaurant: String, cuisine: String, cost: Double, day: String = "Weekday", delivery: Double = 15.0): OrderRow =
    OrderRow("1", "101", restaurant, cuisine, cost, day, "5", "20", delivery)

  private val oneAccepted = StreamState(
    quality = DataQuality.empty.recordAccepted,
    restaurantStats = Map("A" -> (10.0, 15.0, 1)),
    cuisineTotals = Map("Thai" -> 10.0),
    periodTotals = Map("Weekday" -> 10.0)
  )

  test("step adds an accepted row's cost and delivery time to existing restaurant, cuisine, and period") {
    val next = StreamState.step(oneAccepted, Right(row("A", "Thai", 5.0, "Weekday", 25.0)))

    assertEquals(next.restaurantTotals, Map("A" -> 15.0)) // 10.0 + 5.0 = 15.0
    assertEquals(next.restaurantStats, Map("A" -> (15.0, 40.0, 2))) // (10+5, 15+25, 1+1)
    assertEquals(next.cuisineTotals, Map("Thai" -> 15.0)) // 10.0 + 5.0 = 15.0
    assertEquals(next.periodTotals, Map("Weekday" -> 15.0)) // 10.0 + 5.0 = 15.0
    assertEquals(next.quality.accepted, 2) // started at 1, one more accepted row: 1 + 1 = 2
    assertEquals(next.quality.read, 2) // started at 1, an accepted row is also read: 1 + 1 = 2
  }

  test("step creates a new key for a restaurant it has not seen yet") {
    val next = StreamState.step(oneAccepted, Right(row("B", "Thai", 2.0, "Weekend", 20.0)))

    // A untouched at 10.0; B was missing so it starts from 0.0: 0.0 + 2.0 = 2.0
    assertEquals(next.restaurantTotals, Map("A" -> 10.0, "B" -> 2.0))
    // B was missing so it starts from (0.0, 0.0, 0) + (cost=2.0, delivery=20.0, count=1) = (2.0, 20.0, 1)
    assertEquals(next.restaurantStats("B"), (2.0, 20.0, 1))
    assertEquals(next.cuisineTotals, Map("Thai" -> 12.0)) // 10.0 + 2.0 = 12.0
    // Weekday untouched at 10.0; Weekend was missing so it starts from 0.0: 0.0 + 2.0 = 2.0
    assertEquals(next.periodTotals, Map("Weekday" -> 10.0, "Weekend" -> 2.0))
  }

  test("step leaves the totals unchanged for a rejected row and counts the error") {
    val next = StreamState.step(oneAccepted, Left(ParseError.BadNumber(2, "cost_of_the_order", "abc")))

    // rejected row has no valid cost, so no aggregate map changes
    assertEquals(next.restaurantStats, oneAccepted.restaurantStats)
    assertEquals(next.cuisineTotals, oneAccepted.cuisineTotals)
    assertEquals(next.periodTotals, oneAccepted.periodTotals)
    assertEquals(next.quality.rejected, 1) // started at 0: 0 + 1 = 1
    assertEquals(next.quality.badNumber, 1) // started at 0, error is BadNumber: 0 + 1 = 1
    assertEquals(next.quality.accepted, 1) // started at 1, a rejected row adds nothing: 1 + 0 = 1
  }

  test("streaming messy_small.csv gives the same Data Quality and Q1-Q4 as the list version") {
    val loaded = OrderLoader.load(MessySmallPath).fold(err => fail(err.message), identity)
    val state = OrderLoader
      .withRowIterator(MessySmallPath)(iter => iter.foldLeft(StreamState.empty)(StreamState.step))
      .fold(err => fail(err.message), identity)

    // stream result must equal the List version: 14 read, 3 accepted, 11 rejected, same Q1-Q4
    assertEquals(state.quality, loaded.quality)
    assertEquals(TopNAnalysis.fromTotals(state.restaurantTotals), TopNAnalysis.run(loaded.rows))
    assertEquals(ShareAnalysis.fromTotals(state.cuisineTotals), ShareAnalysis.run(loaded.rows))
    assertEquals(TwoConditionsAnalysis.fromAggregates(state.restaurantStats), TwoConditionsAnalysis.run(loaded.rows))
    assertEquals(PeriodChangeAnalysis.fromTotals(state.periodTotals), PeriodChangeAnalysis.run(loaded.rows))
  }

  test("streaming clean_small.csv matches list version on Data Quality and Q1-Q4") {
    val loaded = OrderLoader.load(CleanSmallPath).fold(err => fail(err.message), identity)
    val state = OrderLoader
      .withRowIterator(CleanSmallPath)(iter => iter.foldLeft(StreamState.empty)(StreamState.step))
      .fold(err => fail(err.message), identity)

    // clean_small.csv has 9 valid rows and 0 malformed rows -> read=9, accepted=9, rejected=0
    assertEquals(state.quality, loaded.quality)
    assertEquals(state.quality, DataQuality(read = 9, accepted = 9, rejected = 0, 0, 0, 0, 0))
    // Q1 sums: Noodle Palace=60.00; 3-way tie at 30.00 (Alpha Bistro=15+15, Shake Shack, Inc.=10+20, Zebra Cafe=12+18) -> top 3 drops Zebra Cafe
    val q1 = TopNAnalysis.fromTotals(state.restaurantTotals)
    assertEquals(q1, TopNAnalysis.run(loaded.rows))
    assertEquals(q1.rows.map(_.name), List("Noodle Palace", "Alpha Bistro", "Shake Shack, Inc."))
    // Q2 grand total = 60+15+15+10+20+12+18+25+25 = 200.00 -> 5 cuisines summing to 100.00%
    assertEquals(ShareAnalysis.fromTotals(state.cuisineTotals), ShareAnalysis.run(loaded.rows))
    // Q3: 6 restaurants -> k = ceil(0.20*6) = 2; mean(a2) = (30+10+20+20+24+16)/6 = 20.00 -> only Delta Grill (a1=25.00, a2=10.00 < 20.00)
    assertEquals(TwoConditionsAnalysis.fromAggregates(state.restaurantStats), TwoConditionsAnalysis.run(loaded.rows))
    // Q4: Weekday = 12+18+25+25 = 80.00, Weekend = 60+15+15+10+20 = 120.00 -> Weekend change = (120-80)/80*100 = 50.00%
    assertEquals(PeriodChangeAnalysis.fromTotals(state.periodTotals), PeriodChangeAnalysis.run(loaded.rows))
  }

  test("streaming data/dataset.csv matches list version on Data Quality and Q1-Q4") {
    val loaded = OrderLoader.load(DatasetPath).fold(err => fail(err.message), identity)
    val state = OrderLoader
      .withRowIterator(DatasetPath)(iter => iter.foldLeft(StreamState.empty)(StreamState.step))
      .fold(err => fail(err.message), identity)

    // Full dataset: 1,898 read, 1,898 accepted, 0 rejected; all 4 analyses identical to List version
    assertEquals(state.quality, loaded.quality)
    assertEquals(state.quality.accepted, 1898)
    assertEquals(TopNAnalysis.fromTotals(state.restaurantTotals), TopNAnalysis.run(loaded.rows))
    assertEquals(ShareAnalysis.fromTotals(state.cuisineTotals), ShareAnalysis.run(loaded.rows))
    assertEquals(TwoConditionsAnalysis.fromAggregates(state.restaurantStats), TwoConditionsAnalysis.run(loaded.rows))
    assertEquals(PeriodChangeAnalysis.fromTotals(state.periodTotals), PeriodChangeAnalysis.run(loaded.rows))
  }

package a2

import a2.io.OrderLoader
import a2.model.*

/** Fixture-based loader and data-quality tests for Group 20 (Dataset #4). */
class FixtureLoaderSuite extends munit.FunSuite:

  private val CleanSmallPath = "src/test/resources/fixtures/clean_small.csv"
  private val MessySmallPath = "src/test/resources/fixtures/messy_small.csv"
  private val MessyPath      = "src/test/resources/fixtures/messy.csv"
  private val Q4ZeroPrevPath = "src/test/resources/fixtures/q4_zero_prev.csv"

  test("clean_small.csv loads all 9 valid rows including quoted commas and Not given ratings") {
    val result = OrderLoader.load(CleanSmallPath).fold(err => fail(err.message), identity)

    // 9 non-blank data rows after header, 0 malformed rows -> read=9, accepted=9, rejected=0
    assertEquals(result.quality, DataQuality(read = 9, accepted = 9, rejected = 0, 0, 0, 0, 0))
    assertEquals(result.errors, Nil)
    // Quoted field "Shake Shack, Inc." must unescape to Shake Shack, Inc. (rows 4 and 5, 0-based index 3 and 4)
    assertEquals(result.rows(3).restaurantName, "Shake Shack, Inc.")
    assertEquals(result.rows(4).restaurantName, "Shake Shack, Inc.")
    // Ignored column "rating" contains "Not given" on rows 4 and 8 (index 3 and 7) without failing validation
    assertEquals(result.rows(3).rating, "Not given")
    assertEquals(result.rows(7).rating, "Not given")
  }

  test("clean_small.csv supports hand-verified totals for Q1-Q4 Group 20 inputs") {
    val rows = OrderLoader.load(CleanSmallPath).fold(err => fail(err.message), _.rows)

    // Grand total cost = 60 + 15 + 15 + 10 + 20 + 12 + 18 + 25 + 25 = 200.00
    val totalCost = rows.map(_.costOfTheOrder).sum
    assertEqualsDouble(totalCost, 200.00, 1e-9)

    // Distinct restaurants = 6 (k = ceil(0.20 * 6) = 2 for Q3); mean(a2) across 6 restaurants = (30+20+24+16+10+20)/6 = 20.00
    val byRestaurant = rows.groupBy(_.restaurantName)
    assertEquals(byRestaurant.size, 6)
    // Tied at 30.00 in Q1: Alpha Bistro (15+15=30), Shake Shack, Inc. (10+20=30), Zebra Cafe (12+18=30)
    assertEqualsDouble(byRestaurant("Alpha Bistro").map(_.costOfTheOrder).sum, 30.00, 1e-9)
    assertEqualsDouble(byRestaurant("Shake Shack, Inc.").map(_.costOfTheOrder).sum, 30.00, 1e-9)
    assertEqualsDouble(byRestaurant("Zebra Cafe").map(_.costOfTheOrder).sum, 30.00, 1e-9)

    // Period sums for Q4: Weekday = 12 + 18 + 25 + 25 = 80.00; Weekend = 60 + 15 + 15 + 10 + 20 = 120.00
    val byDay = rows.groupBy(_.dayOfTheWeek).view.mapValues(_.map(_.costOfTheOrder).sum).toMap
    assertEqualsDouble(byDay("Weekday"), 80.00, 1e-9)
    assertEqualsDouble(byDay("Weekend"), 120.00, 1e-9)
  }

  test("messy_small.csv enforces every Section 1.3 rule with exact ParseError counts and lines") {
    val result = OrderLoader.load(MessySmallPath).fold(err => fail(err.message), identity)

    // 3 blank lines skipped; 14 non-blank records -> 3 accepted, 11 rejected (2 + 5 + 3 + 1)
    assertEquals(result.quality.read, 14)
    assertEquals(result.quality.accepted, 3)
    assertEquals(result.quality.rejected, 11)
    assertEquals(result.quality.wrongColumnCount, 2)
    assertEquals(result.quality.missingField, 5)
    assertEquals(result.quality.badNumber, 3)
    assertEquals(result.quality.duplicateRow, 1)

    // Accepted rows: quoted comma, doubled quotes "", and embedded newline
    assertEquals(result.rows.map(_.restaurantName), List("Shake Shack, Inc.", "Joe's \"Best\" Pizza", "Two Line\nNoodles"))

    // Exact ParseError ADT sequence in file order (lines 8..18)
    val expectedErrors: List[ParseError] = List(
      ParseError.DuplicateRow(8),
      ParseError.WrongColumnCount(9, expected = 9, actual = 6),
      ParseError.WrongColumnCount(10, expected = 9, actual = 10),
      ParseError.MissingField(11, "restaurant_name"),
      ParseError.MissingField(12, "cuisine_type"),
      ParseError.MissingField(13, "day_of_the_week"),
      ParseError.MissingField(14, "cost_of_the_order"),
      ParseError.MissingField(15, "delivery_time"),
      ParseError.BadNumber(16, "cost_of_the_order", "abc"),
      ParseError.BadNumber(17, "cost_of_the_order", "NaN"),
      ParseError.BadNumber(18, "delivery_time", "Infinity")
    )
    assertEquals(result.errors, expectedErrors)
  }

  test("q4_zero_prev.csv loads a zero-cost Weekday baseline and positive Weekend period") {
    val result = OrderLoader.load(Q4ZeroPrevPath).fold(err => fail(err.message), identity)

    // 2 valid rows: Weekday=0.00 (previous=0 -> n/a on Weekend change%), Weekend=25.00
    assertEquals(result.quality, DataQuality(read = 2, accepted = 2, rejected = 0, 0, 0, 0, 0))
    assertEqualsDouble(result.rows(0).costOfTheOrder, 0.00, 1e-9)
    assertEquals(result.rows(0).dayOfTheWeek, "Weekday")
    assertEqualsDouble(result.rows(1).costOfTheOrder, 25.00, 1e-9)
    assertEquals(result.rows(1).dayOfTheWeek, "Weekend")
  }

  test("OrderLoader.withRowIterator streams clean_small.csv and messy_small.csv in one pass") {
    val cleanCounts = OrderLoader.withRowIterator(CleanSmallPath) { iter =>
      iter.foldLeft((0, 0)) {
        case ((ok, bad), Right(_)) => (ok + 1, bad)
        case ((ok, bad), Left(_))  => (ok, bad + 1)
      }
    }
    val messyCounts = OrderLoader.withRowIterator(MessySmallPath) { iter =>
      iter.foldLeft((0, 0)) {
        case ((ok, bad), Right(_)) => (ok + 1, bad)
        case ((ok, bad), Left(_))  => (ok, bad + 1)
      }
    }

    // clean_small: 9 accepted + 0 rejected; messy_small: 3 accepted + 11 rejected
    assertEquals(cleanCounts, Right((9, 0)))
    assertEquals(messyCounts, Right((3, 11)))
  }

  test("messy.csv handles leading blank line, quoted numbers, whitespace padding, and malformed-row duplicates") {
    val result = OrderLoader.load(MessyPath).fold(err => fail(err.message), identity)

    // 4 blank lines skipped (including line 1 before header); 17 records -> 7 accepted, 10 rejected (2+3+4+1)
    assertEquals(result.quality, DataQuality(read = 17, accepted = 7, rejected = 10, 2, 3, 4, 1))
    assertEquals(
      result.rows.map(_.restaurantName),
      List("Alpha Grill", "Burger, Bar", "The \"Best\" Deli", "Two Line\nNoodles", "Echo Sushi", "Alpha Grill", "Fig Tree")
    )
    // Line 18 has " 12.50 " (trimmed to 12.50); line 22 has all fields quoted ("5.00")
    assertEqualsDouble(result.rows(4).costOfTheOrder, 12.50, 1e-9)
    assertEqualsDouble(result.rows(6).costOfTheOrder, 5.00, 1e-9)
    // Line 19 is an exact duplicate of accepted line 3; line 20 repeats malformed line 15 so stays BadNumber
    val expectedErrors: List[ParseError] = List(
      ParseError.WrongColumnCount(10, expected = 9, actual = 8),
      ParseError.WrongColumnCount(11, expected = 9, actual = 10),
      ParseError.MissingField(12, "restaurant_name"),
      ParseError.MissingField(13, "cuisine_type"),
      ParseError.MissingField(14, "cost_of_the_order"),
      ParseError.BadNumber(15, "cost_of_the_order", "abc"),
      ParseError.BadNumber(16, "cost_of_the_order", "NaN"),
      ParseError.BadNumber(17, "delivery_time", "Infinity"),
      ParseError.DuplicateRow(19),
      ParseError.BadNumber(20, "cost_of_the_order", "abc")
    )
    assertEquals(result.errors, expectedErrors)
  }


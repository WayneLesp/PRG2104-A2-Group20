package a2

import a2.io.{CsvParser, OrderLoader}
import a2.model.*
import a2.report.ReportFormatter

class OrderLoaderSuite extends munit.FunSuite:

  private val Header =
    "order_id,customer_id,restaurant_name,cuisine_type,cost_of_the_order,day_of_the_week,rating,food_preparation_time,delivery_time"

  test("CsvParser handles quoted commas, doubled quotes, and embedded line breaks") {
    val lines = Iterator(
      Header,
      "1,10,\"Shake Shack, Inc.\",American,12.50,Weekday,Not given,20,15",
      "2,11,\"Joe's \"\"Best\"\" Pizza\",Italian,18.00,Weekend,,25,20",
      "3,12,\"Multi",
      "",
      "Line\",Korean,22.10,Weekday,5,18,12"
    )
    val res = OrderLoader.loadFromLines(lines)
    assert(res.isRight)
    val loadResult = res.toOption.getOrElse(fail("Expected Right(LoadResult)"))
    // 3 non-blank records after header, all valid
    assertEquals(loadResult.quality.read, 3)
    assertEquals(loadResult.quality.accepted, 3)
    assertEquals(loadResult.rows(0).restaurantName, "Shake Shack, Inc.")
    assertEquals(loadResult.rows(1).restaurantName, "Joe's \"Best\" Pizza")
    assertEquals(loadResult.rows(2).restaurantName, "Multi\n\nLine")
    // Verify CsvParser directly on trailing empty fields and empty quoted fields
    assertEquals(CsvParser.parseRecord("a,b,"), Vector("a", "b", ""))
    assertEquals(CsvParser.parseRecord("\"\","), Vector("", ""))
  }

  test("OrderLoader enforces Section 1.3 data-quality rules") {
    val lines = Iterator(
      Header,
      "",
      "   ",
      // 1: valid accepted row (ignored columns order_id, customer_id, rating, food_preparation_time may be empty or non-numeric)
      ",,Valid Empty Ignored,Mexican,9.99,Weekend,,N/A,10",
      // 2: duplicate of row 1 -> DuplicateRow
      ",,Valid Empty Ignored,Mexican,9.99,Weekend,,N/A,10",
      // 3: wrong column count (5 != 9) -> WrongColumnCount
      "4,13,TooFew,American,10.00",
      // 4: missing required field (restaurant_name whitespace-only) -> MissingField
      "5,14,   ,American,10.00,Weekday,4,20,15",
      // 5: non-numeric cost -> BadNumber
      "6,15,Bad1,Thai,abc,Weekday,4,20,15",
      // 6: NaN cost -> BadNumber
      "7,16,Bad2,Thai,NaN,Weekday,4,20,15",
      // 7: Infinity delivery time -> BadNumber
      "8,17,Bad3,Thai,10.00,Weekday,4,20,Infinity",
      // 8: exact copy of malformed row 5 -> still BadNumber (not DuplicateRow of an accepted row)
      "6,15,Bad1,Thai,abc,Weekday,4,20,15"
    )
    val loadResult = OrderLoader.loadFromLines(lines).toOption.getOrElse(fail("Expected Right"))
    // Hand count: 2 blank lines skipped; 8 records after header -> 1 accepted, 7 rejected (1+1+4+1)
    assertEquals(loadResult.quality.read, 8)
    assertEquals(loadResult.quality.accepted, 1)
    assertEquals(loadResult.quality.rejected, 7)
    assertEquals(loadResult.quality.wrongColumnCount, 1)
    assertEquals(loadResult.quality.missingField, 1)
    assertEquals(loadResult.quality.badNumber, 4)
    assertEquals(loadResult.quality.duplicateRow, 1)
  }

  test("OrderLoader.withRowIterator streams lazily and handles missing files safely") {
    val missing = OrderLoader.load("nonexistent/path/missing.csv")
    missing match
      case Left(ParseError.FileError(path, _)) => assertEquals(path, "nonexistent/path/missing.csv")
      case other                               => fail(s"Expected Left(FileError), got $other")

    val streamRes = OrderLoader.withRowIterator("data/dataset.csv") { iter =>
      iter.foldLeft((0, 0)) {
        case ((ok, bad), Right(_)) => (ok + 1, bad)
        case ((ok, bad), Left(_))  => (ok, bad + 1)
      }
    }
    // data/dataset.csv has 1,898 valid rows and 0 rejected rows
    assertEquals(streamRes, Right((1898, 0)))
  }

  test("ReportFormatter formats DATA QUALITY and Q1-Q4 with 2 dp and pipe separators") {
    val quality = DataQuality(read = 10, accepted = 8, rejected = 2, wrongColumnCount = 1, missingField = 1, badNumber = 0, duplicateRow = 0)
    val report = ReportFormatter.formatReport(
      quality,
      List(
        "Q1" -> AnalysisOutput.TopNResult(List(AnalysisOutput.RankedRow(1, "Shake Shack, Inc.", 12.5))),
        "Q2" -> AnalysisOutput.GroupAggregateResult(List(AnalysisOutput.GroupValueRow("American", 33.3333))),
        "Q3" -> AnalysisOutput.TwoConditionsResult(List(AnalysisOutput.TwoConditionRow("Joe's", 18.0, 20.0))),
        "Q4" -> AnalysisOutput.PeriodChangeResult(
          List(
            AnalysisOutput.PeriodChangeRow("Weekday", None),
            AnalysisOutput.PeriodChangeRow("Weekend", Some(-0.001))
          )
        )
      )
    )
    // Hand-formatted: 12.5 -> 12.50, 33.3333 -> 33.33, None -> n/a, -0.001 -> 0.00
    val expected =
      """== DATA QUALITY ==
        |read|10
        |accepted|8
        |rejected|2
        |wrong_column_count|1
        |missing_field|1
        |bad_number|0
        |duplicate_row|0
        |== Q1 ==
        |1|Shake Shack, Inc.|12.50
        |== Q2 ==
        |American|33.33
        |== Q3 ==
        |Joe's|18.00|20.00
        |== Q4 ==
        |Weekday|n/a
        |Weekend|0.00""".stripMargin
    assertEquals(report, expected)
  }

  test("OrderLoader rejects CSV headers missing required columns and handles empty input safely") {
    val badHeader = Iterator("order_id,restaurant_name,cuisine_type,day_of_the_week")
    val missingRes = OrderLoader.loadFromLines(badHeader)
    // Required columns cost_of_the_order and delivery_time are absent -> Left(MissingHeaderColumns)
    assertEquals(
      missingRes,
      Left(ParseError.MissingHeaderColumns(List("cost_of_the_order", "delivery_time")))
    )

    // 0 lines -> empty LoadResult with all DataQuality counts at 0
    val emptyRes = OrderLoader.loadFromLines(Iterator.empty)
    assertEquals(emptyRes, Right(LoadResult(Nil, Nil, DataQuality.empty)))
  }


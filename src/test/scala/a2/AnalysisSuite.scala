package a2

import a2.analysis.*
import a2.io.OrderLoader
import a2.model.*
import a2.model.AnalysisOutput.*
import a2.report.ReportFormatter

/** Unit tests for Q1–Q4 analyses and full report pipeline using hand-checkable fixtures. */
class AnalysisSuite extends munit.FunSuite:

  private val CleanSmallPath = "src/test/resources/fixtures/clean_small.csv"
  private val Q1TiesPath     = "src/test/resources/fixtures/q1_ties.csv"
  private val Q3CutPath      = "src/test/resources/fixtures/q3_cut.csv"
  private val Q4PeriodsPath  = "src/test/resources/fixtures/q4_periods.csv"
  private val Q4ZeroPrevPath = "src/test/resources/fixtures/q4_zero_prev.csv"
  private val HeaderOnlyPath = "src/test/resources/fixtures/header_only.csv"

  private def loadRows(path: String): List[OrderRow] =
    OrderLoader.load(path).fold(err => fail(err.message), _.rows)

  test("Q1 TopNAnalysis returns top 3 restaurants by sum with alphabetical tie-breaking on clean_small.csv") {
    val rows = loadRows(CleanSmallPath)
    val res  = TopNAnalysis.run(rows)

    // Hand sums: Noodle Palace=60.00; 3-way tie at 30.00 -> Alpha Bistro (15+15), Shake Shack, Inc. (10+20), Zebra Cafe (12+18)
    // Alphabetical tie-break keeps Alpha Bistro (#2) and Shake Shack, Inc. (#3), cutting off Zebra Cafe after N=3
    val expected = List(
      RankedRow(1, "Noodle Palace", 60.00),
      RankedRow(2, "Alpha Bistro", 30.00),
      RankedRow(3, "Shake Shack, Inc.", 30.00)
    )
    assertEquals(res.rows, expected)
  }

  test("Q1 TopNAnalysis breaks ties after rounding to 2 decimal places on q1_ties.csv") {
    val rows = loadRows(Q1TiesPath)
    val res  = TopNAnalysis.run(rows)

    // Sums: Echo=20.00, Charlie=10.01; rounded to 2 dp, Alpha(9.999)->10.00, Bravo(10.001)->10.00, Delta(10.004)->10.00
    // Alphabetical tie-break at 10.00 picks Alpha as rank 3
    assertEquals(res.rows.map(_.name), List("Echo", "Charlie", "Alpha"))
    assertEqualsDouble(res.rows(0).value, 20.00, 1e-9) // Echo = 20.00
    assertEqualsDouble(res.rows(1).value, 10.01, 1e-9) // Charlie = 10.01
    assertEqualsDouble(res.rows(2).value, 9.999, 1e-9) // Alpha raw sum = 9.999 (2 dp = 10.00)
  }

  test("Q2 ShareAnalysis computes exact cuisine percentage shares summing to 100 on clean_small.csv") {
    val rows = loadRows(CleanSmallPath)
    val res  = ShareAnalysis.run(rows)

    // Grand total = 60+15+15+10+20+12+18+25+25 = 200.00
    // Shares: American=(10+20+12+18)/200*100=30.00, Chinese=60/200*100=30.00, Italian=30/200*100=15.00,
    // Japanese=25/200*100=12.50, Mexican=25/200*100=12.50 (total = 100.00)
    val expected = List(
      GroupValueRow("American", 30.00),
      GroupValueRow("Chinese", 30.00),
      GroupValueRow("Italian", 15.00),
      GroupValueRow("Japanese", 12.50),
      GroupValueRow("Mexican", 12.50)
    )
    assertEquals(res.rows.map(_.key), expected.map(_.key)) // alphabetical: American, Chinese, Italian, Japanese, Mexican
    res.rows.zip(expected).foreach { case (actual, exp) =>
      assertEqualsDouble(actual.value, exp.value, 1e-9) // matches hand-calculated share in expected above
    }
    assertEqualsDouble(res.rows.map(_.value).sum, 100.00, 1e-9) // 30 + 30 + 15 + 12.5 + 12.5 = 100.00
  }

  test("Q3 TwoConditionsAnalysis selects top 20% by mean cost with delivery faster than overall mean on clean_small.csv") {
    val rows = loadRows(CleanSmallPath)
    val res  = TwoConditionsAnalysis.run(rows)

    // 6 restaurants -> k = ceil(0.20 * 6) = 2: Noodle Palace (a1=60, a2=30) & Delta Grill (a1=25, a2=10, beats Echo Sushi alphabetically)
    // Mean of a2 across all 6 restaurants = (30 + 10 + 20 + 20 + 24 + 16) / 6 = 120 / 6 = 20.00
    // Delta Grill passes (10.00 < 20.00); Noodle Palace fails (30.00 >= 20.00)
    assertEquals(res.rows.size, 1)
    assertEquals(res.rows.head.name, "Delta Grill")
    assertEqualsDouble(res.rows.head.a1, 25.00, 1e-9) // (25.00) / 1 = 25.00
    assertEqualsDouble(res.rows.head.a2, 10.00, 1e-9) // (10.00) / 1 = 10.00
  }

  test("Q3 TwoConditionsAnalysis enforces exact ceil(0.20 * 10) = 2 cutoff on q3_cut.csv") {
    val rows = loadRows(Q3CutPath)
    val res  = TwoConditionsAnalysis.run(rows)

    // 10 restaurants -> k = ceil(0.20 * 10) = 2: R01 (a1=(50+40)/2=45.00, a2=(10+20)/2=15.00) and R02 (a1=44.00, a2=14.00)
    // Overall mean a2 across R01..R10 = (15+14+12+35+22+18+30+25+16+28) / 10 = 215 / 10 = 21.50
    // Both R01 (15 < 21.5) and R02 (14 < 21.5) pass; R03 (a1=30, a2=12) is excluded by k=2
    assertEquals(res.rows.map(_.name), List("R01", "R02"))
    assertEqualsDouble(res.rows(0).a1, 45.00, 1e-9) // (50 + 40) / 2 = 45.00
    assertEqualsDouble(res.rows(0).a2, 15.00, 1e-9) // (10 + 20) / 2 = 15.00
    assertEqualsDouble(res.rows(1).a1, 44.00, 1e-9) // 44.00
    assertEqualsDouble(res.rows(1).a2, 14.00, 1e-9) // 14.00
  }

  test("Q3 TwoConditionsAnalysis uses strict < comparison when a top-20% restaurant equals the delivery threshold") {
    val rows = List(
      OrderRow("1", "1", "FastTop", "Thai", 50.00, "Weekday", "5", "20", 15.0),
      OrderRow("2", "2", "TieTop", "Thai", 40.00, "Weekday", "5", "20", 20.0),
      OrderRow("3", "3", "Rest3", "Thai", 10.00, "Weekday", "5", "20", 20.0),
      OrderRow("4", "4", "Rest4", "Thai", 10.00, "Weekday", "5", "20", 20.0),
      OrderRow("5", "5", "Rest5", "Thai", 10.00, "Weekday", "5", "20", 20.0),
      OrderRow("6", "6", "Rest6", "Thai", 10.00, "Weekday", "5", "20", 25.0)
    )
    val res = TwoConditionsAnalysis.run(rows)
    // 6 restaurants -> k = ceil(0.20 * 6) = 2: FastTop (a1=50, a2=15) and TieTop (a1=40, a2=20)
    // Overall mean(a2) = (15 + 20 + 20 + 20 + 20 + 25) / 6 = 120 / 6 = 20.00
    // Strict < keeps FastTop (15 < 20) and excludes TieTop (20 == 20)
    assertEquals(res.rows.map(_.name), List("FastTop"))
    assertEqualsDouble(res.rows.head.a1, 50.00, 1e-9) // 50.00
    assertEqualsDouble(res.rows.head.a2, 15.00, 1e-9) // 15.00
  }

  test("Q3 TwoConditionsAnalysis breaks ties on a1 after rounding to 2 decimal places") {
    val rows = List(
      OrderRow("1", "1", "TopOne", "Thai", 50.00, "Weekday", "5", "20", 10.0),
      OrderRow("2", "2", "AlphaTie", "Thai", 19.999, "Weekday", "5", "20", 12.0),
      OrderRow("3", "3", "BravoTie", "Thai", 20.001, "Weekday", "5", "20", 12.0),
      OrderRow("4", "4", "CharlieTie", "Thai", 20.004, "Weekday", "5", "20", 12.0),
      OrderRow("5", "5", "Slow1", "Thai", 10.00, "Weekday", "5", "20", 37.0),
      OrderRow("6", "6", "Slow2", "Thai", 10.00, "Weekday", "5", "20", 37.0)
    )
    val res = TwoConditionsAnalysis.run(rows)
    // 6 restaurants -> k = ceil(0.20 * 6) = 2: #1 is TopOne (a1=50.00)
    // At 2 dp, AlphaTie (19.999->20.00), BravoTie (20.001->20.00), and CharlieTie (20.004->20.00) tie -> alphabetical picks AlphaTie
    // Overall mean(a2) = (10 + 12 + 12 + 12 + 37 + 37) / 6 = 120 / 6 = 20.00; TopOne (10 < 20) and AlphaTie (12 < 20) both pass
    assertEquals(res.rows.map(_.name), List("TopOne", "AlphaTie"))
    assertEqualsDouble(res.rows(0).a1, 50.00, 1e-9)  // 50.00 / 1 = 50.00
    assertEqualsDouble(res.rows(0).a2, 10.00, 1e-9)  // 10.0 / 1 = 10.00
    assertEqualsDouble(res.rows(1).a1, 19.999, 1e-9) // 19.999 / 1 = 19.999 (rounds to 20.00 at 2 dp)
    assertEqualsDouble(res.rows(1).a2, 12.00, 1e-9)  // 12.0 / 1 = 12.00
  }

  test("Q4 PeriodChangeAnalysis computes percentage change and handles zero previous period as n/a") {
    val cleanRows = loadRows(CleanSmallPath)
    val cleanRes  = PeriodChangeAnalysis.run(cleanRows)
    // Weekday = 12 + 18 + 25 + 25 = 80.00; Weekend = 60 + 15 + 15 + 10 + 20 = 120.00
    // Change = (120.00 - 80.00) / 80.00 * 100 = 50.00
    assertEquals(cleanRes.rows.size, 1) // 2 periods -> 1 change row
    assertEquals(cleanRes.rows.head.period, "Weekend")
    assertEqualsDouble(cleanRes.rows.head.changePercent.getOrElse(fail("Expected Some")), 50.00, 1e-9) // (120 - 80) / 80 * 100 = 50.00

    val zeroPrevRows = loadRows(Q4ZeroPrevPath)
    val zeroPrevRes  = PeriodChangeAnalysis.run(zeroPrevRows)
    // Weekday = 0.00, Weekend = 25.00 -> previous period is 0, so changePercent = None ("n/a")
    assertEquals(zeroPrevRes.rows, List(PeriodChangeRow("Weekend", None)))

    val periodRows = loadRows(Q4PeriodsPath)
    val periodRes  = PeriodChangeAnalysis.run(periodRows)
    // A = 20+20 = 40.00, B = 0.00, C = 30+10 = 40.00
    // B: (0 - 40) / 40 * 100 = -100.00; C: prev B = 0 -> None ("n/a")
    assertEquals(periodRes.rows.map(_.period), List("B", "C"))
    assertEqualsDouble(periodRes.rows(0).changePercent.getOrElse(fail("Expected Some")), -100.00, 1e-9) // (0 - 40) / 40 * 100 = -100.00
    assertEquals(periodRes.rows(1).changePercent, None) // prev B = 0.00 -> n/a
  }

  test("AnalysisRegistry runs Q1-Q4 polymorphically and handles empty header_only.csv safely") {
    val cleanResult = OrderLoader.load(CleanSmallPath).fold(err => fail(err.message), identity)
    val sections    = AnalysisRegistry.all.map(a => a.name -> a.run(cleanResult.rows))
    val formatted   = ReportFormatter.formatReport(cleanResult.quality, sections)

    // Hand-checked clean_small.csv summary: 9 valid rows (0 rejected); Q1 top 3 = 60.00, 30.00, 30.00;
    // Q2 shares out of 200.00 = 30.00, 30.00, 15.00, 12.50, 12.50; Q3 = Delta Grill (25.00, 10.00 < 20.00);
    // Q4 = Weekend (120 - 80) / 80 * 100 = 50.00
    val expected =
      """== DATA QUALITY ==
        |read|9
        |accepted|9
        |rejected|0
        |wrong_column_count|0
        |missing_field|0
        |bad_number|0
        |duplicate_row|0
        |== Q1 ==
        |1|Noodle Palace|60.00
        |2|Alpha Bistro|30.00
        |3|Shake Shack, Inc.|30.00
        |== Q2 ==
        |American|30.00
        |Chinese|30.00
        |Italian|15.00
        |Japanese|12.50
        |Mexican|12.50
        |== Q3 ==
        |Delta Grill|25.00|10.00
        |== Q4 ==
        |Weekend|50.00""".stripMargin
    assertEquals(formatted, expected)

    val emptyRows = loadRows(HeaderOnlyPath)
    // header_only.csv has 0 data rows after the header -> empty list
    assertEquals(emptyRows, Nil)
    // With 0 rows, every analysis produces an empty result list without throwing
    val emptyOutputs = AnalysisRegistry.all.map(_.run(emptyRows))
    assertEquals(
      emptyOutputs,
      List(
        TopNResult(Nil),
        GroupAggregateResult(Nil),
        TwoConditionsResult(Nil),
        PeriodChangeResult(Nil)
      )
    )
  }

  test("a fifth analysis with a new AnalysisOutput shape formats without editing ReportFormatter") {
    final case class OrderCountResult(count: Int) extends AnalysisOutput:
      override def outputRows: List[List[OutputField]] =
        List(List(OutputField.Text("total_orders"), OutputField.Whole(count)))

    val fifthAnalysis: Analysis[OrderCountResult] = new Analysis[OrderCountResult]:
      override val name: String = "Q5"
      override def run(rows: Seq[OrderRow]): OrderCountResult = OrderCountResult(rows.size)

    val rows = loadRows(CleanSmallPath)
    val allWithFifth: List[Analysis[AnalysisOutput]] = AnalysisRegistry.all :+ fifthAnalysis
    val sections = allWithFifth.map(a => a.name -> a.run(rows))
    val q5Section = ReportFormatter.formatAnalysis(sections.last._1, sections.last._2)
    // clean_small.csv has 9 accepted rows -> count = 9, joined by ReportFormatter as "total_orders|9"
    assertEquals(q5Section, "== Q5 ==\ntotal_orders|9")
  }

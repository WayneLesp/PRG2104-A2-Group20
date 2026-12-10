package a2.report

import a2.model.*
import java.util.Locale

/** Pure report formatter for the fixed Section 1.4 output format.
  *
  * Formats `== DATA QUALITY ==` and `== Q1 ==`..`== Q4 ==` using `|` field
  * separators, whole numbers for counts, and 2 decimal places (`Locale.ROOT`)
  * for floating-point values.
  */
object ReportFormatter:

  /** Formats a floating-point number to exactly 2 decimal places with `.` separator.
    *
    * @param value numeric value to format
    * @return string rounded to 2 decimal places (normalizing `"-0.00"` to `"0.00"`)
    */
  def formatNumber(value: Double): String =
    val formatted = String.format(Locale.ROOT, "%.2f", Double.box(value))
    if formatted == "-0.00" then "0.00" else formatted

  /** Formats the `== DATA QUALITY ==` section.
    *
    * Starts with `read|n`, `accepted|n`, `rejected|n`, followed by per-error counts.
    *
    * @param quality aggregate data-quality statistics
    * @return formatted section string
    */
  def formatDataQuality(quality: DataQuality): String =
    val lines = List(
      "== DATA QUALITY ==",
      s"read|${quality.read}",
      s"accepted|${quality.accepted}",
      s"rejected|${quality.rejected}",
      s"wrong_column_count|${quality.wrongColumnCount}",
      s"missing_field|${quality.missingField}",
      s"bad_number|${quality.badNumber}",
      s"duplicate_row|${quality.duplicateRow}"
    )
    lines.mkString("\n")

  /** Formats a single analytical section (`== Q1 ==`..`== Q4 ==`).
    *
    * @param sectionName header label without `==` delimiters (e.g. `"Q1"`)
    * @param output      structured [[AnalysisOutput]] to render
    * @return formatted section string
    */
  def formatAnalysis(sectionName: String, output: AnalysisOutput): String =
    val bodyLines: List[String] = output match
      case AnalysisOutput.TopNResult(rows) =>
        rows.map(r => s"${r.rank}|${r.name}|${formatNumber(r.value)}")
      case AnalysisOutput.GroupAggregateResult(rows) =>
        rows.map(r => s"${r.key}|${formatNumber(r.value)}")
      case AnalysisOutput.TwoConditionsResult(rows) =>
        rows.map(r => s"${r.name}|${formatNumber(r.a1)}|${formatNumber(r.a2)}")
      case AnalysisOutput.PeriodChangeResult(rows) =>
        rows.map(r => s"${r.period}|${r.changePercent.fold("n/a")(formatNumber)}")
    (s"== $sectionName ==" :: bodyLines).mkString("\n")

  /** Formats the complete five-section report for standard output.
    *
    * @param quality  data-quality summary from loading
    * @param sections ordered `(sectionName, output)` pairs for Q1–Q4
    * @return complete formatted report string
    */
  def formatReport(
    quality: DataQuality,
    sections: Seq[(String, AnalysisOutput)]
  ): String =
    val renderedSections = formatDataQuality(quality) +: sections.map { case (name, output) =>
      formatAnalysis(name, output)
    }
    renderedSections.mkString("\n")

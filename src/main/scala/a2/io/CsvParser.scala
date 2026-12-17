package a2.io

import scala.annotation.tailrec

/** Pure RFC 4180 CSV record splitter and field parser.
  *
  * Supports quoted fields containing commas, doubled quotes (`""`), and embedded
  * line breaks, while skipping blank lines outside quoted fields.
  */
// ai-assisted: #2 (B)
object CsvParser:

  /** Lazily groups physical lines into `(startLineNumber, rawRecord)` pairs.
    *
    * Blank lines outside an open quoted field are skipped and do not produce records.
    * A UTF-8 BOM (`\uFEFF`) on the very first line is stripped automatically.
    *
    * @param lines iterator of physical lines (with line terminators already stripped)
    * @return lazy iterator of `(1-based start line number, normalized raw record text)`
    */
  def recordIterator(lines: Iterator[String]): Iterator[(Int, String)] =
    @tailrec
    def readNext(
      lineNum: Int,
      startLine: Int,
      acc: List[String],
      inQuotes: Boolean
    ): Option[((Int, String), Int)] =
      if !lines.hasNext then
        if acc.isEmpty then None
        else Some(((startLine, acc.reverse.mkString("\n")), lineNum))
      else
        val rawLine     = lines.next()
        val nextLineNum = lineNum + 1
        val line =
          if nextLineNum == 1 && rawLine.startsWith("\uFEFF") then rawLine.substring(1)
          else rawLine
        if acc.isEmpty && line.trim.isEmpty then
          readNext(nextLineNum, 0, Nil, inQuotes = false)
        else
          val newStart     = if acc.isEmpty then nextLineNum else startLine
          val nextInQuotes = toggleQuotes(line, inQuotes)
          val nextAcc      = line :: acc
          if !nextInQuotes then
            Some(((newStart, nextAcc.reverse.mkString("\n")), nextLineNum))
          else
            readNext(nextLineNum, newStart, nextAcc, nextInQuotes)

    Iterator.unfold(0)(lineNum => readNext(lineNum, 0, Nil, inQuotes = false))

  private enum FieldState:
    case StartOfField, Unquoted, InQuotes, AfterClosingQuote

  /** Parses a single logical RFC 4180 CSV record into its unescaped field values.
    *
    * @param record raw record text (possibly containing embedded `\n` inside quotes)
    * @return vector of field values in column order
    */
  def parseRecord(record: String): Vector[String] =
    val (fieldsRev, currentRev, _) =
      record.foldLeft((List.empty[String], List.empty[Char], FieldState.StartOfField)) {
        case ((fields, cur, FieldState.StartOfField), '"') =>
          (fields, cur, FieldState.InQuotes)
        case ((fields, cur, FieldState.StartOfField), ',') =>
          ("" :: fields, Nil, FieldState.StartOfField)
        case ((fields, cur, FieldState.StartOfField), ch) =>
          (fields, ch :: cur, FieldState.Unquoted)
        case ((fields, cur, FieldState.Unquoted), ',') =>
          (cur.reverse.mkString :: fields, Nil, FieldState.StartOfField)
        case ((fields, cur, FieldState.Unquoted), ch) =>
          (fields, ch :: cur, FieldState.Unquoted)
        case ((fields, cur, FieldState.InQuotes), '"') =>
          (fields, cur, FieldState.AfterClosingQuote)
        case ((fields, cur, FieldState.InQuotes), ch) =>
          (fields, ch :: cur, FieldState.InQuotes)
        case ((fields, cur, FieldState.AfterClosingQuote), '"') =>
          (fields, '"' :: cur, FieldState.InQuotes)
        case ((fields, cur, FieldState.AfterClosingQuote), ',') =>
          (cur.reverse.mkString :: fields, Nil, FieldState.StartOfField)
        case ((fields, cur, FieldState.AfterClosingQuote), _) =>
          (fields, cur, FieldState.AfterClosingQuote)
      }
    (currentRev.reverse.mkString :: fieldsRev).reverse.toVector

  private def toggleQuotes(line: String, inQuotes: Boolean): Boolean =
    line.foldLeft(inQuotes)((q, ch) => if ch == '"' then !q else q)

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

  /** Parses a single logical RFC 4180 CSV record into its unescaped field values.
    *
    * @param record raw record text (possibly containing embedded `\n` inside quotes)
    * @return vector of field values in column order
    */
  def parseRecord(record: String): Vector[String] =
    @tailrec
    def skipToCommaOrEnd(pos: Int): Int =
      if pos >= record.length || record.charAt(pos) == ',' then pos
      else skipToCommaOrEnd(pos + 1)

    @tailrec
    def readQuoted(pos: Int, segStart: Int, chunks: List[String]): (String, Int) =
      if pos >= record.length then
        val value = (record.substring(segStart, pos) :: chunks).reverse.mkString
        (value, pos)
      else if record.charAt(pos) == '"' then
        if pos + 1 < record.length && record.charAt(pos + 1) == '"' then
          val chunk = record.substring(segStart, pos + 1)
          readQuoted(pos + 2, pos + 2, chunk :: chunks)
        else
          val value    = (record.substring(segStart, pos) :: chunks).reverse.mkString
          val afterPos = skipToCommaOrEnd(pos + 1)
          (value, afterPos)
      else
        readQuoted(pos + 1, segStart, chunks)

    @tailrec
    def parseFields(idx: Int, acc: List[String]): Vector[String] =
      if idx >= record.length then
        ("" :: acc).reverse.toVector
      else if record.charAt(idx) == '"' then
        val (value, sepIdx) = readQuoted(idx + 1, idx + 1, Nil)
        if sepIdx < record.length && record.charAt(sepIdx) == ',' then
          parseFields(sepIdx + 1, value :: acc)
        else
          (value :: acc).reverse.toVector
      else
        val commaIdx = record.indexOf(',', idx)
        if commaIdx < 0 then
          (record.substring(idx) :: acc).reverse.toVector
        else
          parseFields(commaIdx + 1, record.substring(idx, commaIdx) :: acc)

    parseFields(0, Nil)

  @tailrec
  private def toggleQuotes(line: String, inQuotes: Boolean, idx: Int = 0): Boolean =
    if idx >= line.length then inQuotes
    else if line.charAt(idx) == '"' then toggleQuotes(line, !inQuotes, idx + 1)
    else toggleQuotes(line, inQuotes, idx + 1)

package a2.model

/** Algebraic data type representing all domain-level row validation errors. */
sealed trait ParseError:
  /** 1-based physical line number where the failing CSV record begins. */
  def lineNumber: Int

/** Concrete [[ParseError]] cases corresponding to Section 1.3 data-quality rules. */
object ParseError:
  /** Record has a different number of fields than the CSV header.
    *
    * @param lineNumber 1-based starting line number of the record
    * @param expected   number of columns in the header
    * @param actual     number of fields parsed in this record
    */
  final case class WrongColumnCount(lineNumber: Int, expected: Int, actual: Int) extends ParseError

  /** A column required by submission.json is empty after trimming.
    *
    * @param lineNumber 1-based starting line number of the record
    * @param column     name of the missing column
    */
  final case class MissingField(lineNumber: Int, column: String) extends ParseError

  /** A numeric column in submission.json failed to parse as a finite Double.
    *
    * @param lineNumber 1-based starting line number of the record
    * @param column     name of the numeric column
    * @param raw        raw unparsed field text
    */
  final case class BadNumber(lineNumber: Int, column: String, raw: String) extends ParseError

  /** Record text is identical to an earlier accepted record.
    *
    * @param lineNumber 1-based starting line number of the duplicate record
    */
  final case class DuplicateRow(lineNumber: Int) extends ParseError

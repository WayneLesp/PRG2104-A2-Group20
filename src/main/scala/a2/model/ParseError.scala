package a2.model

/** Algebraic data type representing all CSV file, header, and row validation errors. */
sealed trait ParseError:
  /** Human-readable error message for diagnostics and CLI output. */
  def message: String

/** Concrete [[ParseError]] cases covering I/O, header validation, and Section 1.3 row rules. */
object ParseError:
  /** File could not be opened or read.
    *
    * @param path   path that failed to open or read
    * @param reason underlying I/O error description
    */
  final case class FileError(path: String, reason: String) extends ParseError:
    override def message: String = s"Failed to read '$path': $reason"

  /** CSV header is missing one or more required columns from `submission.json`.
    *
    * @param missing sorted names of missing required columns
    */
  final case class MissingHeaderColumns(missing: List[String]) extends ParseError:
    override def message: String =
      s"CSV header is missing required column(s): ${missing.mkString(", ")}"

  /** Row-level validation errors corresponding to Section 1.3 data-quality rules. */
  sealed trait RowError extends ParseError:
    /** 1-based physical line number where the failing CSV record begins. */
    def lineNumber: Int

  /** Record has a different number of fields than the CSV header.
    *
    * @param lineNumber 1-based starting line number of the record
    * @param expected   number of columns in the header
    * @param actual     number of fields parsed in this record
    */
  final case class WrongColumnCount(lineNumber: Int, expected: Int, actual: Int) extends RowError:
    override def message: String =
      s"Line $lineNumber: expected $expected columns, found $actual"

  /** A column required by `submission.json` is empty after trimming.
    *
    * @param lineNumber 1-based starting line number of the record
    * @param column     name of the missing column
    */
  final case class MissingField(lineNumber: Int, column: String) extends RowError:
    override def message: String =
      s"Line $lineNumber: missing required field '$column'"

  /** A numeric column in `submission.json` failed to parse as a finite `Double`.
    *
    * @param lineNumber 1-based starting line number of the record
    * @param column     name of the numeric column
    * @param raw        raw unparsed field text
    */
  final case class BadNumber(lineNumber: Int, column: String, raw: String) extends RowError:
    override def message: String =
      s"Line $lineNumber: invalid number '$raw' in column '$column'"

  /** Record text is identical to an earlier accepted record.
    *
    * @param lineNumber 1-based starting line number of the duplicate record
    */
  final case class DuplicateRow(lineNumber: Int) extends RowError:
    override def message: String =
      s"Line $lineNumber: duplicate row"

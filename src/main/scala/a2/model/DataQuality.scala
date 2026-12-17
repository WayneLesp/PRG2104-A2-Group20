package a2.model

/** Immutable summary of CSV loading and validation counts.
  *
  * @param read             total non-blank data records encountered after the header
  * @param accepted         number of valid unique records accepted
  * @param rejected         number of records rejected due to a [[ParseError]]
  * @param wrongColumnCount count of [[ParseError.WrongColumnCount]] rejections
  * @param missingField     count of [[ParseError.MissingField]] rejections
  * @param badNumber        count of [[ParseError.BadNumber]] rejections
  * @param duplicateRow     count of [[ParseError.DuplicateRow]] rejections
  */
final case class DataQuality(
  read: Int,
  accepted: Int,
  rejected: Int,
  wrongColumnCount: Int,
  missingField: Int,
  badNumber: Int,
  duplicateRow: Int
):
  /** Returns a new [[DataQuality]] updated for one accepted record. */
  def recordAccepted: DataQuality =
    copy(read = read + 1, accepted = accepted + 1)

  /** Returns a new [[DataQuality]] updated for one rejected record.
    *
    * @param error the [[ParseError.RowError]] describing why the record was rejected
    */
  def recordError(error: ParseError.RowError): DataQuality =
    error match
      case _: ParseError.WrongColumnCount =>
        copy(read = read + 1, rejected = rejected + 1, wrongColumnCount = wrongColumnCount + 1)
      case _: ParseError.MissingField =>
        copy(read = read + 1, rejected = rejected + 1, missingField = missingField + 1)
      case _: ParseError.BadNumber =>
        copy(read = read + 1, rejected = rejected + 1, badNumber = badNumber + 1)
      case _: ParseError.DuplicateRow =>
        copy(read = read + 1, rejected = rejected + 1, duplicateRow = duplicateRow + 1)

/** Factory and initial value for [[DataQuality]]. */
object DataQuality:
  /** Zero-initialized [[DataQuality]] accumulator. */
  val empty: DataQuality = DataQuality(
    read = 0,
    accepted = 0,
    rejected = 0,
    wrongColumnCount = 0,
    missingField = 0,
    badNumber = 0,
    duplicateRow = 0
  )

/** Complete result of loading a CSV file into memory.
  *
  * @param rows    accepted [[OrderRow]] values in file order
  * @param errors  rejected [[ParseError]] values in file order
  * @param quality aggregate data-quality statistics
  */
final case class LoadResult(
  rows: List[OrderRow],
  errors: List[ParseError],
  quality: DataQuality
)

package a2.io

import a2.model.*
import scala.io.Source
import scala.util.Using

/** Loads and validates CSV datasets into [[OrderRow]] records using RFC 4180 rules.
  *
  * Enforces Section 1.3 data-quality rules:
  *   - skips blank lines outside quotes without counting them;
  *   - rejects rows with wrong column counts, missing required fields, non-finite/bad
  *     numeric values, and exact duplicate records;
  *   - ignores columns not named in `submission.json`.
  */
object OrderLoader:

  private final case class HeaderSchema(
    expectedCols: Int,
    headerNames: Vector[String],
    restaurantIdx: Int,
    cuisineIdx: Int,
    costIdx: Int,
    dayIdx: Int,
    deliveryTimeIdx: Int,
    orderIdIdx: Option[Int],
    customerIdIdx: Option[Int],
    ratingIdx: Option[Int],
    prepTimeIdx: Option[Int]
  )

  /** Loads all rows and data-quality counts from a CSV file path.
    *
    * @param path path to the CSV file
    * @return `Right(LoadResult)` on success, or `Left(ParseError)` on I/O or header error
    */
  def load(path: String): Either[ParseError, LoadResult] =
    withRowIterator(path)(collectLoadResult)

  /** Loans a lazy single-pass `Iterator[Either[ParseError.RowError, OrderRow]]` backed by a
    * `scala.io.Source` managed via `scala.util.Using`.
    *
    * Designed for both batch loading and D3 single-pass streaming without materializing
    * all rows into a `List`.
    *
    * @param path path to the CSV file
    * @param use  consumer function executed before the underlying `Source` is closed
    * @tparam A   result type returned by the consumer
    * @return `Right(result)` on success, or `Left(ParseError)` on I/O or header error
    */
  def withRowIterator[A](path: String)(
    use: Iterator[Either[ParseError.RowError, OrderRow]] => A
  ): Either[ParseError, A] =
    Using(Source.fromFile(path, "UTF-8")) { source =>
      streamFromLines(source.getLines()).map(use)
    }.toEither.left
      .map(err => ParseError.FileError(path, Option(err.getMessage).getOrElse(err.getClass.getSimpleName)))
      .flatten

  /** Loads all rows and data-quality counts directly from an iterator of lines.
    *
    * Useful for deterministic unit tests over in-memory fixtures.
    *
    * @param lines iterator of physical lines
    * @return `Right(LoadResult)` on success, or `Left(ParseError)` if required headers are missing
    */
  def loadFromLines(lines: Iterator[String]): Either[ParseError, LoadResult] =
    streamFromLines(lines).map(collectLoadResult)

  /** Builds a lazy `Iterator[Either[ParseError.RowError, OrderRow]]` from physical lines.
    *
    * @param lines iterator of physical lines
    * @return `Right(iterator)` if the file is empty or has a valid header, else `Left(ParseError)`
    */
  def streamFromLines(
    lines: Iterator[String]
  ): Either[ParseError, Iterator[Either[ParseError.RowError, OrderRow]]] =
    val recordIter = CsvParser.recordIterator(lines)
    if !recordIter.hasNext then
      Right(Iterator.empty)
    else
      val (_, headerRaw) = recordIter.next()
      val headerFields   = CsvParser.parseRecord(headerRaw).map(_.trim)
      buildSchema(headerFields).map { schema =>
        Iterator.unfold(Set.empty[Long]) { seenFingerprints =>
          if !recordIter.hasNext then None
          else
            val (lineNum, rawRecord) = recordIter.next()
            val fingerprint          = rowFingerprint(rawRecord)
            validateRecord(lineNum, rawRecord, fingerprint, schema, seenFingerprints) match
              case Right(row) => Some((Right(row), seenFingerprints + fingerprint))
              case Left(err)  => Some((Left(err), seenFingerprints))
        }
      }

  private def collectLoadResult(iter: Iterator[Either[ParseError.RowError, OrderRow]]): LoadResult =
    val (revRows, revErrors, quality) =
      iter.foldLeft((List.empty[OrderRow], List.empty[ParseError.RowError], DataQuality.empty)) {
        case ((rowsAcc, errsAcc, dq), Right(row)) =>
          (row :: rowsAcc, errsAcc, dq.recordAccepted)
        case ((rowsAcc, errsAcc, dq), Left(err)) =>
          (rowsAcc, err :: errsAcc, dq.recordError(err))
      }
    LoadResult(revRows.reverse, revErrors.reverse, quality)

  private def buildSchema(headerFields: Vector[String]): Either[ParseError, HeaderSchema] =
    val indexByName = headerFields.zipWithIndex.toMap
    val missingHeaders = OrderRow.RequiredColumns.toList.sorted.filterNot(indexByName.contains)
    if missingHeaders.nonEmpty then
      Left(ParseError.MissingHeaderColumns(missingHeaders))
    else
      Right(
        HeaderSchema(
          expectedCols = headerFields.length,
          headerNames = headerFields,
          restaurantIdx = indexByName(OrderRow.RestaurantName),
          cuisineIdx = indexByName(OrderRow.CuisineType),
          costIdx = indexByName(OrderRow.CostOfTheOrder),
          dayIdx = indexByName(OrderRow.DayOfTheWeek),
          deliveryTimeIdx = indexByName(OrderRow.DeliveryTime),
          orderIdIdx = indexByName.get(OrderRow.OrderId),
          customerIdIdx = indexByName.get(OrderRow.CustomerId),
          ratingIdx = indexByName.get(OrderRow.Rating),
          prepTimeIdx = indexByName.get(OrderRow.FoodPreparationTime)
        )
      )

  private def validateRecord(
    lineNum: Int,
    rawRecord: String,
    fingerprint: Long,
    schema: HeaderSchema,
    seenFingerprints: Set[Long]
  ): Either[ParseError.RowError, OrderRow] =
    val fields = CsvParser.parseRecord(rawRecord)
    if fields.length != schema.expectedCols then
      Left(ParseError.WrongColumnCount(lineNum, schema.expectedCols, fields.length))
    else
      findMissingRequired(lineNum, fields, schema) match
        case Some(err) => Left(err)
        case None =>
          for
            cost         <- parseNumericField(lineNum, OrderRow.CostOfTheOrder, fields(schema.costIdx))
            deliveryTime <- parseNumericField(lineNum, OrderRow.DeliveryTime, fields(schema.deliveryTimeIdx))
            _            <- checkDuplicate(lineNum, fingerprint, seenFingerprints)
          yield OrderRow(
            orderId = optionalField(fields, schema.orderIdIdx),
            customerId = optionalField(fields, schema.customerIdIdx),
            restaurantName = fields(schema.restaurantIdx),
            cuisineType = fields(schema.cuisineIdx),
            costOfTheOrder = cost,
            dayOfTheWeek = fields(schema.dayIdx),
            rating = optionalField(fields, schema.ratingIdx),
            foodPreparationTime = optionalField(fields, schema.prepTimeIdx),
            deliveryTime = deliveryTime
          )

  private def findMissingRequired(
    lineNum: Int,
    fields: Vector[String],
    schema: HeaderSchema
  ): Option[ParseError.MissingField] =
    schema.headerNames.zipWithIndex.collectFirst {
      case (colName, idx) if OrderRow.RequiredColumns.contains(colName) && fields(idx).trim.isEmpty =>
        ParseError.MissingField(lineNum, colName)
    }

  private def parseNumericField(lineNum: Int, column: String, raw: String): Either[ParseError.RowError, Double] =
    raw.trim.toDoubleOption
      .filter(d => !d.isNaN && !d.isInfinite)
      .toRight(ParseError.BadNumber(lineNum, column, raw))

  private def checkDuplicate(
    lineNum: Int,
    fingerprint: Long,
    seenFingerprints: Set[Long]
  ): Either[ParseError.RowError, Unit] =
    if seenFingerprints.contains(fingerprint) then Left(ParseError.DuplicateRow(lineNum))
    else Right(())

  private val FnvOffsetBasis: Long = 0xcbf29ce484222325L
  private val FnvPrime: Long       = 0x100000001b3L

  private def rowFingerprint(rawRecord: String): Long =
    rawRecord.foldLeft(FnvOffsetBasis)((h, ch) => (h ^ ch.toLong) * FnvPrime)

  private def optionalField(fields: Vector[String], idxOpt: Option[Int]): String =
    idxOpt.flatMap(fields.lift).getOrElse("")

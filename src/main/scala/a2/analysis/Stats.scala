package a2.analysis

/** Reusable generic statistics and aggregation helpers shared across analyses. */
object Stats:

  private val DisplayScale = 2

  /** Returns the first `n` items after sorting them by their key.
    *
    * @tparam A type for items in the sequence
    * @tparam K item sorting key type with an `Ordering`
    * @param xs  the sequence of items
    * @param n   maximum number of returned items
    * @param key sorting key extraction function
    * @return the first `n` items after sorting
    */
  def topN[A, K: Ordering](xs: Seq[A], n: Int)(key: A => K): Seq[A] = // ai-assisted: #5 (R)
    xs.sortBy(key).take(n)

  /** Calculates the arithmetic mean of `f` over `xs` in a single pass.
    * Returns `0.0` if the sequence is empty.
    *
    * @tparam A type for items in the sequence
    * @param xs the items to average
    * @param f  function extracting a `Double` from each item
    * @return the arithmetic mean, or `0.0` if empty
    */
  def meanBy[A](xs: Seq[A])(f: A => Double): Double = // ai-assisted: #5 (R)
    if xs.isEmpty then 0.0
    else
      val (sum, count) = xs.foldLeft((0.0, 0)) { case ((s, c), x) => (s + f(x), c + 1) }
      sum / count

  /** Groups items by `key` and sums `value` for each group in a single pass.
    *
    * @tparam A item type
    * @tparam K group key type
    * @param xs    sequence of items to aggregate
    * @param key   grouping key extractor
    * @param value numeric value extractor
    * @return map from each group key to the sum of its extracted values
    */
  def sumBy[A, K](xs: Seq[A])(key: A => K)(value: A => Double): Map[K, Double] =
    xs.groupMapReduce(key)(value)(_ + _)

  /** Rounds a `Double` to 2 decimal places (`HALF_UP`) for display-level tie-breaking.
    *
    * @param value numeric value to round
    * @return rounded `BigDecimal` at scale 2
    */
  def round2dp(value: Double): BigDecimal =
    BigDecimal(value).setScale(DisplayScale, BigDecimal.RoundingMode.HALF_UP)

  /** Shared multiplier converting a ratio or percentile denominator (`100.0`). */
  val PercentScale: Double = 100.0

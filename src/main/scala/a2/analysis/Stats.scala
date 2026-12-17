package a2.analysis

/** Some basic stats functions. */
object Stats:

  /** Returns the first n items after sorting them by their key.
    *
    * @tparam A type for items in the sequence
    * @tparam K item sorting type
    * @param xs the list of items
    * @param n number of returned items
    * @param key sorting function
    * @return the first n items after sorting
    */
  def topN[A, K: Ordering](xs: Seq[A], n: Int)(key: A => K): Seq[A] = // ai-assisted: #5 (R)
    val result = xs.sortBy(x => key(x))
    result.take(n)

  /** Calculates the average value of the items.
    * Returns 0.0 if the sequence is empty.
    *
    * @tparam A type for items in the sequence
    * @param xs the items to calculate the average from
    * @param f function to get a Double from each item
    * @return the average, or 0.0 if empty
    */
  def meanBy[A](xs: Seq[A])(f: A => Double): Double = // ai-assisted: #5 (R)
    if xs.isEmpty then
      0.0
    else
      xs.map(x => f(x)).sum / xs.length

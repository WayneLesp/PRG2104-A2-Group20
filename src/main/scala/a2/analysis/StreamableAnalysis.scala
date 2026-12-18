package a2.analysis

import a2.model.*

/** Analysis that can compute its result directly from a single-pass [[StreamState]].
  *
  * Allows [[AnalysisRegistry.all]] to be executed polymorphically by both the
  * `List`-based (`a2.analyse`) and streaming (`a2.analyseStream`) entry points.
  *
  * @tparam R covariant result type produced by this analysis
  */
trait StreamableAnalysis[+R <: AnalysisOutput] extends Analysis[R]:
  /** Computes this analysis result from pre-accumulated streaming aggregates.
    *
    * @param state immutable single-pass aggregates accumulated by [[StreamState.step]]
    * @return computed analysis result
    */
  def runStream(state: StreamState): R

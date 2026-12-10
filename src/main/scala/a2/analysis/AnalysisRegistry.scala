package a2.analysis

import a2.model.*

/** Registry of analytical questions executed polymorphically by `a2.Main`.
  *
  * Stubs are provided for Q1–Q4 so the Architect's `io -> analysis -> report` pipeline
  * compiles and runs cleanly; the Coder replaces each stub with its full implementation.
  */
object AnalysisRegistry:

  private final case class StubAnalysis(
    override val name: String,
    emptyOutput: AnalysisOutput
  ) extends Analysis[AnalysisOutput]:
    override def run(rows: Seq[OrderRow]): AnalysisOutput = emptyOutput

  /** Ordered list of all active analyses (`Q1` through `Q4`). */
  val all: List[Analysis[AnalysisOutput]] = List(
    StubAnalysis("Q1", AnalysisOutput.TopNResult(Nil)),
    StubAnalysis("Q2", AnalysisOutput.GroupAggregateResult(Nil)),
    StubAnalysis("Q3", AnalysisOutput.TwoConditionsResult(Nil)),
    StubAnalysis("Q4", AnalysisOutput.PeriodChangeResult(Nil))
  )

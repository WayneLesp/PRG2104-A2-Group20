package a2.analysis

import a2.model.*

/** Keeps all the analysis questions in one place. */
object AnalysisRegistry:

  /** List of all analysis questions from Q1 to Q4. */
  val all: List[StreamableAnalysis[AnalysisOutput]] = List( // ai-assisted: #10 (R)
    TopNAnalysis,
    ShareAnalysis,
    TwoConditionsAnalysis,
    PeriodChangeAnalysis
  )

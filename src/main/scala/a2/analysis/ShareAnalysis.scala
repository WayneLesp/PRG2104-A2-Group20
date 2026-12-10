package a2.analysis
import a2.model.*
import a2.model.AnalysisOutput.*
object ShareAnalysis extends Analysis[AnalysisOutput]:

    override val name: String = "Q2"

    def run(rows: Seq[OrderRow]): AnalysisOutput = {
    val totalsByCuisine: Map[String, Double] =
        rows
        .groupBy(_.cuisineType)
        .view
        .mapValues(_.map(_.costOfTheOrder).sum)
        .toMap

    // sum the total
    val total = totalsByCuisine.values.sum

    // fallback for dividing by zero
    val revenue: List[GroupValueRow] = if (total == 0.0) {
        List()
    } else {
        val asList = totalsByCuisine.toList
        val sorted = asList.sortBy((pair) => pair._1)
        sorted.map((item) => {
        val name = item._1
        val money = item._2
        val pct = money / total * 100.0
        GroupValueRow(name, pct)
        })
    }

    return GroupAggregateResult(revenue)
    }
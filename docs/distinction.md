# D3: Single-Pass Streaming

Run: `sbt "streamSmallHeap data/dataset.csv"`

## What the Program Does

Unlike the `List` pipeline, `a2.analyseStream` reads one CSV record at a time without materializing `List[OrderRow]` or retaining raw row text. It runs every analysis in `AnalysisRegistry.all` polymorphically via `StreamableAnalysis.runStream`, printing `DATA QUALITY` and `Q1`–`Q4` matching `sbt run` byte-for-byte.

## Design Choices

`OrderLoader.withRowIterator` streams records lazily via `Iterator` inside `Using`, and `foldLeft` consumes the file once. `StreamState.step` builds a new immutable `StreamState` per record: rejected rows update error counts, while accepted rows update per-restaurant `(costSum, deliverySum, count)` tuples (Q1/Q3), per-cuisine totals (Q2), and per-period totals (Q4). No `var` or mutable collections are used.

## Memory & Limitations

For duplicate detection without storing full row strings, `OrderLoader` stores a 64-bit FNV-1a fingerprint (`Set[Long]`) per accepted row. Memory still grows linearly with accepted rows (rather than strictly O(distinct keys)) and carries negligible 64-bit hash-collision risk, but cuts per-row retention enough that under `-Xmx64m`, `streamSmallHeap` succeeds on 300k and 500k rows (`bench/big_500k.csv`, 501,072 rows, ~4.5 s) where `listSmallHeap` hits `OutOfMemoryError` at 300k.

## Runtime Benchmark

Ten alternating paired `sbt` runs on `bench/big_300k.csv` (299,884 rows, normal heap):

|Version|Median|Mean|Range|
|---|---|---|---|
|List (Q1–Q4)|1212 ms|1316 ms|1116–1764 ms|
|Stream (Q1–Q4)|853 ms|909 ms|794–1208 ms|

Streaming won all 10 pairs (~1.4× faster).

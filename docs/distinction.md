# D3: Single-Pass Streaming

Run: `sbt "streamSmallHeap data/dataset.csv"`

## What the Program Does

Unlike the `List`-based pipeline, the streaming version reads one CSV record at a time and keeps only per-key running aggregates. It prints `DATA QUALITY` and `Q1`–`Q4`, matching `sbt run` byte-for-byte.

## Design Choices

`OrderLoader.withRowIterator` streams records lazily via `Iterator` inside `Using`, and `foldLeft` consumes the file once. `StreamState.step` builds a new immutable `StreamState` per record: rejected rows increment error counts, while accepted rows update per-restaurant `(costSum, deliverySum, count)` tuples (feeding both Q1 and Q3), per-cuisine revenue totals (Q2), and per-period revenue totals (Q4). Neither `var` nor mutable collections are used. Sharing `TopNAnalysis.fromTotals`, `ShareAnalysis.fromTotals`, `TwoConditionsAnalysis.fromAggregates`, and `PeriodChangeAnalysis.fromTotals` guarantees identical `Q1`–`Q4` outputs.

## Memory & Limitations

Exact duplicate detection requires `OrderLoader` to retain accepted raw lines in a `Set[String]`, so memory still grows linearly with file size rather than being strictly O(distinct keys). Under `-Xmx64m`, `streamSmallHeap` succeeded on 300,000 rows (`bench/big_300k.csv`) where `listSmallHeap` threw `OutOfMemoryError`, and both OOMed at 500,000 rows. Row hashing cuts memory with slight collision risk, while skipping duplicate checks bounds memory to distinct keys at the cost of inaccurate `duplicate_row` counts.

## Runtime Benchmark

Both versions computed the full report (`DATA QUALITY` and `Q1`–`Q4`) on `bench/big_300k.csv` (299,884 rows, normal heap):

|Version|Run 1|Run 2|Run 3|
|---|---|---|---|
|List (Q1–Q4)|2126 ms|1749 ms|1886 ms|
|Stream (Q1–Q4)|967 ms|866 ms|946 ms|

Timings used `bench/big_300k.csv` from `python bench/make_big.py data/dataset.csv bench/big_300k.csv 158` (264 copies for 500k). Computing the same four analyses, streaming ran roughly 2× faster across all three runs by avoiding both `List[OrderRow]` materialization and four separate passes over 300k rows.

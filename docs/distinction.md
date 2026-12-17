# D3: Single-Pass Streaming

Run: `sbt "streamSmallHeap data/dataset.csv"`

## What the Program Does

Unlike the `List` pipeline, the streaming version reads one CSV record at a time and keeps only per-key running aggregates. It prints `DATA QUALITY` and `Q1`–`Q4`, matching `sbt run` byte-for-byte (using `-Dstdout.encoding=UTF-8` for consistent Windows output).

## Design Choices

`OrderLoader.withRowIterator` streams records lazily via `Iterator` inside `Using`, and `foldLeft` consumes the file once. `StreamState.step` builds a new immutable `StreamState` per record: rejected rows update error counts, while accepted rows update per-restaurant `(costSum, deliverySum, count)` tuples (Q1/Q3), per-cuisine totals (Q2), and per-period totals (Q4). No `var` or mutable collections are used. Reusing each analysis's `fromTotals`/`fromAggregates` helper guarantees identical outputs.

## Memory & Limitations

Exact duplicate detection requires retaining accepted raw lines in a `Set[String]`, so memory grows linearly with file size rather than strictly O(distinct keys). Under `-Xmx64m`, `streamSmallHeap` succeeded on 300k rows (`bench/big_300k.csv`) where `listSmallHeap` hit `OutOfMemoryError`; both OOMed at 500k rows. Row hashing cuts memory with slight collision risk; skipping duplicate checks bounds memory to distinct keys but sacrifices exact `duplicate_row` counts.

## Runtime Benchmark

Ten alternating paired `sbt` runs on `bench/big_300k.csv` (299,884 rows, normal heap; generated via `python bench/make_big.py data/dataset.csv bench/big_300k.csv 158`, 264 copies for 500k):

|Version|Median|Mean|Range|
|---|---|---|---|
|List (Q1–Q4)|1212 ms|1316 ms|1116–1764 ms|
|Stream (Q1–Q4)|853 ms|909 ms|794–1208 ms|

Streaming won all 10 pairs, running ~1.4× faster by avoiding `List[OrderRow]` materialization and four separate passes.

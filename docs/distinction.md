# D3: Single-Pass Streaming

Run: `sbt "streamSmallHeap data/dataset.csv"`

## What the Program Does

Unlike the `List`-based pipeline, the streaming version reads one CSV record at a time and keeps only running totals. It prints `DATA QUALITY`, `Q1`, and `Q2`, matching `sbt run` byte-for-byte.

## Design Choices

`OrderLoader.withRowIterator` streams records lazily via `Iterator` inside `Using`, and `foldLeft` consumes the file once. `StreamState.step` builds a new immutable `StreamState` per record: rejected rows increment error counts, while accepted rows update restaurant and cuisine totals. Neither `var` nor mutable collections are used. Sharing `TopNAnalysis.fromTotals` and `ShareAnalysis.fromTotals` guarantees identical `Q1` and `Q2` outputs.

## Memory & Limitations

Exact duplicate detection requires `OrderLoader` to retain accepted raw lines in a `Set[String]`, so memory still grows with file size. Under `-Xmx64m`, `streamSmallHeap` succeeded on 300,000 rows (`bench/big_300k.csv`) where `listSmallHeap` threw `OutOfMemoryError`, and OOMed at 500,000 rows. Row hashing cuts memory with slight collision risk, while skipping duplicate checks bounds memory to distinct keys at the cost of inaccurate `duplicate_row` counts.

## Runtime Benchmark

|Version|Run 1|Run 2|Run 3|
|---|---|---|---|
|List|1219 ms|1087 ms|1060 ms|
|Stream|952 ms|945 ms|1085 ms|

Timings used `bench/big_300k.csv` (normal heap) from `python bench/make_big.py data/dataset.csv bench/big_300k.csv 158` (264 copies for 500k). Streaming ran faster by avoiding materializing a `List`.

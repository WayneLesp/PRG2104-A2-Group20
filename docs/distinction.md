# D3: Single-pass streaming

Run: sbt "streamSmallHeap data/dataset.csv"

# What the program does:

The normal version loads every row into memory first, the streaming version reads the file one row at a time only keeping the running totals. Then it prints out the Data Quality, Q1, Q2, that match sbt run.

# Design Choices:

The file is read with iterator "OrderLoader.withRowIterator", to avoid unnecessary rows being saved in memory. foldLeft goes through the entire file once. For each row the step function builds a new state, this leads a bad row to just bump the error counts and a good row to add its cost to its restaurant and cuisine. Nothing changes in place so var is never used. Both versions share the same fromTotals code for Q1 and Q2, so they won't mismatch data.

# Limitations:

The program isn't very efficient with duplicates, to spot them, the loader remembers every accepted row so the memory grows with the file.
In a 64MB heap, 300,000 rows worked, while 500,000 ran out of memory. While some fixes were possible, a hash per row leads to less memory and a small chance for false duplicates, or no duplicate check at all, giving bounded memory but wrong Data Quality counts.

# Run-Time:
| Version | Run 1 | Run 2 | Run 3 |
|---|---|---|---|
| List | 1219 ms | 1087 ms | 1060 ms |
| Stream | 952 ms | 945 ms | 1085 ms |

Files Used: 

-bench/big_300k.csv
-bench/big_500k.csv

Streaming averaged a time of 994ms while the list version averaged 1122ms, the main reason is the Streaming version doesn't build a big list before running.
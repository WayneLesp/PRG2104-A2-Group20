# ai-assisted: #12 (R)
"""Make a large benchmark CSV by repeating data/dataset.csv with fresh order_ids.

Usage (from the project folder):
    python bench/make_big.py <dataset.csv> <out.csv> <copies>
Files used for the D3 benchmark (1,898 rows per copy):
    python bench/make_big.py data/dataset.csv bench/big_300k.csv 158
    python bench/make_big.py data/dataset.csv bench/big_500k.csv 264
Each copy rewrites the first field (order_id) so no row is an exact duplicate.
"""
import sys

src, out, copies = sys.argv[1], sys.argv[2], int(sys.argv[3])
with open(src, encoding="utf-8", newline="") as f:
    lines = f.read().split("\n")
header, rows = lines[0], [l for l in lines[1:] if l.strip()]
next_id = 10_000_000
with open(out, "w", encoding="utf-8", newline="\n") as f:
    f.write(header + "\n")
    for _ in range(copies):
        for row in rows:
            rest = row.split(",", 1)[1]
            f.write(f"{next_id},{rest}\n")
            next_id += 1
print(out, copies * len(rows), "rows")

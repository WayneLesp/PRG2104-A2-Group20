# PRG2104 Assignment 2 — Group 20

Food Systems Data Analytics with Scala 3 Collections (NYC Restaurants — Food Ordering & Delivery).

## Project Overview

| Field | Details |
| :--- | :--- |
| **Group Number** | `20` |
| **Dataset** | #4 — [NYC Restaurants — Food Ordering & Delivery](https://www.kaggle.com/datasets/ahsan81/food-ordering-and-delivery-app-dataset) |
| **Dataset Licence** | [CC0: Public Domain](https://creativecommons.org/publicdomain/zero/1.0/) |
| **Data File (`data/dataset.csv`)** | Full downloaded file (`1,898` records) |
| **Distinction Challenge** | **D3** — Single-Pass Streaming |

## Group Parameters (`G = 20`)

| Parameter | Rule | Value |
| :--- | :--- | :--- |
| **N (Top-N size)** | `3 + (20 mod 5)` | **3** |
| **AGG (Q2 aggregate)** | `20 mod 3 = 2` | **Percentage share of the grand total** |
| **P (Q3 percentile cut)** | `20 + 5 × (20 mod 4)` | **20%** |
| **Q4 twist** | `20 mod 4 = 0` | **Change** (`period\|change%`) |

## Team Roles

| Role | Member (Name & ID) | Primary Responsibilities |
| :--- | :--- | :--- |
| **Architect** | `Wayne Bertrand Lesperance 25018177` | Package structure, case-class model, `ParseError` ADT, RFC 4180 CSV loader, data-quality report, PR reviews |
| **Coder** | `Abdulrahman Alkadi 25012048` | Q1–Q4 analyses, generic helpers, Distinction Challenge (D3) |
| **Documenter** | `Clara Annabelle Widjaya 24153751` | README, unit tests & fixtures, Section 4 discussion, Template 2 & AI Code Review Exhibit |

## Q4 Interpretation

> Running on `data/dataset.csv` shows that weekend NYC restaurant order revenue is **150.98% higher** than weekday revenue (`$22,392.60` across `1,351` weekend orders vs. `$8,922.22` across `547` weekday orders).

## How to Run

### Standard Run (default dataset)
```bash
sbt "run data/dataset.csv"
```

### Run on a Custom CSV File
```bash
sbt "run path/to/file.csv"
```

### Distinction Challenge (D3 — Single-Pass Streaming under `-Xmx64m`)
```bash
sbt "streamSmallHeap data/dataset.csv"
```
See `docs/distinction.md` for design choices, heap limits, and benchmark results.

### Compile & Test
```bash
sbt clean compile
sbt test
```


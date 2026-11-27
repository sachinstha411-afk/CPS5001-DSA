# Retail Distribution and Stock Optimisation System (CPS5001)

A Java 21+ project with a graphical dashboard (Swing). It needs no extra libraries and covers all six requirements in the brief. The non-GUI code only uses Java features from the CPS5001 Moodle material (HashMap/HashSet/ArrayList, Queue with LinkedList, lambdas as comparators, simple generics). The Swing GUI is an extra that only displays results. Pictures of every screen are in the `screenshots` folder.

## Packages (folders)

| Package | Classes | What it does | Brief requirement |
|---|---|---|---|
| `app` | `Main`, `ConsoleDemo`, `Tests`, `Benchmark` | Starts the program. `Main` opens the dashboard, or runs `console`, `test` or `benchmark` mode. 31 tests (no JUnit) and timings at n = 1,000 / 10,000 / 100,000 | all, testing, evaluation |
| `model` | `Product`, `Supplier`, `Location`, `DistributionCentre`, `Store`, `SalesRecord`, `Transfer`, `Allocation`, `RankEntry`, `Road` | Domain model and small data classes | 1 |
| `structures` | `Sorter`, `Searcher`, `MinHeap`, `RequestQueue` | Own data structures and algorithms: **merge sort**, insertion sort, **top-k with a heap**, **binary search**, lower/upper bound, **min-heap**, **indexed binary max-heap** (O(log n) add, poll, cancel, re-prioritise) | 2, 4, 5, 6 |
| `inventory` | `Inventory` | Stores everything and keeps the indexes (hash maps, category index, which centres hold product X, total stock per product, sorted arrays for binary search) | 1, 4, 6 |
| `requests` | `ReplenishmentRequest`, `RequestStatus` | A store's request plus its priority score | 2 |
| `allocation` | `AllocationStrategy`, `FairShareStrategy`, `GreedyPriorityStrategy`, `FirstComeFirstServedStrategy`, `AllocationEngine`, `StockRebalancer` | Interface with three interchangeable strategies, the engine that raises, prioritises and allocates requests and handles live events, and proactive stock moves between centres | 2, 3, 6 |
| `analysis` | `DemandAnalyser`, `DemandForecaster`, `DataGenerator` | Aggregation, ranking, seasonality, weekday pattern, spikes (z-score), trend (least squares), shortages, forecasting with a backtest, and the seeded data generator | 5 |
| `network` | `RoadNetwork` | **Graph** of roads as an adjacency list, BFS connectivity check, own **Dijkstra** with the min-heap | 1, 3, 6 |
| `gui` | `Dashboard`, `Gui`, `OverviewTab`, `InventoryTab`, `RequestsTab`, `AllocationTab`, `DemandTab`, `EventsTab`, `ForecastTab`, `BarChart`, `LineChart`, `NetworkMap` | The window, one class per tab, shared helpers, and charts and the map drawn with Java 2D | all |

## The dashboard

| Tab | What you can do | Brief requirement |
|---|---|---|
| Overview | Key figures, a map of the road network, a shortest-route finder (Dijkstra), stock per centre, sales per category | 1, 6 |
| 1. Inventory | Find by code (binary search vs hash map timing), search by name, filter by category, find products below a threshold, rank by stock (merge sort), add or remove a product, set stock at a centre | 1, 4 |
| 2. Requests | The priority queue as a table. Raise low-stock requests, add, cancel, escalate, double the demand, process next or process all | 2, 4 |
| 3. Allocation | The brief's example of 750 units requested. Pick a strategy, drag the slider, and compare all three in a table | 3 |
| 4-5. Demand Analysis | Best and worst sellers, stores, seasonal patterns, weekly pattern, demand spikes, trends, stock shortages | 4, 5 |
| 6. Live Events | A delivery arrives, an urgent request, a product becomes unavailable, a centre runs out, a cancellation, a demand surge, a new day | 6 |
| 7. Forecast & Positioning | Forecast chart for a product, the backtest against a simple average, and a plan to move stock between centres | 5, 6 |

## Repository contents

| Folder | Contents |
|---|---|
| `src` | Source code, one folder per package |
| `dist` | `SachinProjectCPS5001.jar`, the runnable build |
| `docs` | The technical report as a PDF |
| `screenshots` | Pictures of every dashboard screen |
| `pom.xml` | Maven project file used by NetBeans |

## Installation and configuration

1. Install **Java 21 or newer** (for example Eclipse Temurin from adoptium.net). Check it with `java -version`.
2. Download the repository: **Code > Download ZIP** on GitHub and unzip it, or `git clone` the repository link.
3. No other libraries, database or settings are needed. All data is generated when the program starts, with a fixed random seed, so the results are the same on every run.
4. Optional: install Apache NetBeans to open and edit the source code.

## Running it

### Runnable JAR (quickest)
Double-click `dist/SachinProjectCPS5001.jar`, or from inside the project folder:

```bash
java -jar dist/SachinProjectCPS5001.jar
```

Add `console`, `test` or `benchmark` at the end to run the text version, the 31 tests or the benchmark.

### Apache NetBeans
1. Choose **File > Open Project**, select the `SACHIN PROJECT CPS5001` folder and click **Open Project**.
2. Press **F6** (Run Project). The dashboard opens after about a second.
3. For the text version, open `src/app/ConsoleDemo.java`, right-click it and choose **Run File**.
4. For the tests, run `src/app/Tests.java` the same way. You should see `31 passed, 0 failed`.
5. For the benchmark, run `src/app/Benchmark.java`.

### Terminal
From inside the project folder (Git Bash):

```bash
javac -d out $(find src -name "*.java")
```

```bash
java -cp out app.Main
```

```bash
java -cp out app.Main console
```

```bash
java -cp out app.Main test
```

```bash
java -cp out app.Main benchmark
```

## A good order for a demo
1. **Overview:** most stores on the map are red, because they have products below their reorder level.
2. **2. Requests:** look at the queue, then click **Process all requests**.
3. Back on **Overview**, the stores are green and the shipment lines show where stock came from.
4. **3. Allocation:** drag the slider down to 200 and watch how the stock is shared out.
5. **6. Live Events:** click **Receive delivery**, then try the other buttons and watch the charts and the log.
6. **4-5. Demand Analysis:** go through the sub-tabs.

## Reading order for the code
`inventory.Inventory`, `structures.RequestQueue`, `requests.ReplenishmentRequest.computeScore`, `allocation.AllocationEngine`, `allocation.FairShareStrategy`, `network.RoadNetwork`, `analysis.DemandAnalyser`, `analysis.DemandForecaster`, then the `gui` tab classes to see how each button calls them.

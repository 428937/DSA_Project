# DSA Project · Real Estate Listings

A Java Swing desktop application for managing real estate listings. Built for a Data Structures and Algorithms course, it connects custom collections and search and sort algorithms to a Turkish-language interface and a local data file.

![Emlak İlanları desktop window showing sample listings](docs/emlak-ilanlari.png)

## Run locally

Install **JDK 17 or newer** and open a terminal in a graphical desktop session. The application has no external dependencies.

```sh
git clone https://github.com/428937/DSA_Project.git
cd DSA_Project
```

**Linux and macOS**

```sh
javac --release 17 -encoding UTF-8 -d bin src/Main.java src/models/*.java src/ui/*.java src/yonetici/*.java
java -cp bin Main
```

**Windows PowerShell**

```powershell
$sources = @(Get-ChildItem src -Recurse -Filter '*.java' -File | ForEach-Object FullName)
javac --release 17 -encoding UTF-8 -d bin $sources
java -cp bin Main
```

The first launch starts with an empty list. To explore with six fictional listings, launch with a copy of the sample file.

| Shell | Demo command |
| --- | --- |
| Linux / macOS | `mkdir -p data && cp examples/ilanlar.txt data/demo.txt && java -cp bin Main --data data/demo.txt` |
| Windows PowerShell | `New-Item -ItemType Directory -Force data \| Out-Null; Copy-Item examples/ilanlar.txt data/demo.txt; java -cp bin Main --data data/demo.txt` |

## What you can do

- **İlanlar** lets you add, inspect, edit, and delete listings. Click a table header to sort by that column.
- **Arama ve Filtreleme** combines case-insensitive Turkish name and location searches with property type, inclusive price bounds, and inclusive area bounds. Blank bounds leave the range open. The sort menu applies to the filtered results.
- **Favoriler** lets you remove the selected favorite or clear the list in one undoable operation. The toolbar toggles the selected listing's favorite status.
- **İstatistikler** shows listing and favorite counts, average price and area, the price range, and up to ten recent operations in the current session.
- Use **Geri Al** and **Yinele** or **Ctrl+Z** and **Ctrl+Y** outside text fields. The current session retains up to 50 undoable changes. Numeric input accepts a decimal comma or decimal point without thousands separators.

## Data structures in use

| Structure or algorithm | Application and complexity |
| --- | --- |
| Singly linked list | Stores listings in display order. Appending is O(1). Looking up an ID or filtering the collection takes O(n) record visits. |
| Stack | Two custom stacks track undo and redo. Moving the top entry takes O(1). Pruning the oldest entry scans at most 51 entries. |
| Queue | A bounded FIFO queue keeps the last ten successful operations. Enqueue and dequeue are O(1). |
| Binary search tree | Indexes listings by price and then ID so equal-price listings remain distinct. Median-first rebuilding keeps the index height O(log n). Reading an extreme takes O(log n). |
| Merge Sort | Sorts filtered listings by price in O(k log k) for k results. The algorithms class also demonstrates linear and binary search, Bubble Sort, Quick Sort, Selection Sort, and Insertion Sort. |

A successful write rebuilds the price index in O(n log n) and saves the full listing file. Favorites are stored with the listings. The source is split into [data structures and algorithms](src/models), [application and storage logic](src/yonetici), and [Swing screens](src/ui).

## Saved files

The default path is `data/ilanlar.txt`, relative to the working directory. Use `--data <path>` to select another file. The current UTF-8 format preserves decimal precision, blank descriptions, separators, and multiline text. Valid legacy records are upgraded on the next successful save. If a file cannot be read or contains an invalid record, the app reports the problem and preserves the file. Simultaneous sessions check for changes before saving to avoid overwriting each other's work.

## Run the tests

**Linux and macOS**

```sh
javac --release 17 -encoding UTF-8 -Xlint:all -Werror -d bin src/Main.java src/models/*.java src/ui/*.java src/yonetici/*.java tests/*.java
java -Djava.awt.headless=true -cp bin RegressionTests
java -cp bin SwingSmokeTest
```

**Windows PowerShell**

```powershell
$sources = @(Get-ChildItem src, tests -Recurse -Filter '*.java' -File | ForEach-Object FullName)
javac --release 17 -encoding UTF-8 -Xlint:all -Werror -d bin $sources
java '-Djava.awt.headless=true' -cp bin RegressionTests
java -cp bin SwingSmokeTest
```

The Swing smoke test needs a display. On Linux CI, it runs with `xvfb-run -a java -cp bin SwingSmokeTest`.

## License

[MIT](LICENSE)

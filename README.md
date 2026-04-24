# CSE112 Smart City Transportation Network Optimization

This workspace now contains the Java version of the project in a standard layout:

- Java CLI: `java_version/src/main/java/smartcity/core/SmartCityOptimizer.java`
- JavaFX GUI: `java_version/src/main/java/smartcity/core/SmartCityFxApp.java`
- CSV data: `java_version/src/main/resources/data/`

Refactored structure:

- Standard Java layout:
  - `java_version/src/main/java/` for application source code
  - `java_version/src/main/resources/data/` for CSV inputs

The Java version implements the required components from the instructions:

1. Modified MST (Kruskal) for infrastructure network design
2. Dijkstra shortest path and time-dependent shortest path
3. A* emergency routing to medical facilities
4. Dynamic programming for public transit scheduling
5. Dynamic programming for maintenance budget allocation
6. Greedy traffic signal optimization
7. Greedy emergency preemption prioritization
8. Memoization for repeated route planning calls

## Run Java Version

From the workspace root:

```powershell
$javaFiles = Get-ChildItem java_version/src/main/java -Recurse -Filter *.java | ForEach-Object FullName
javac $javaFiles
java -cp java_version/src/main/java smartcity.core.SmartCityOptimizer
```

## Run JavaFX GUI

From the workspace root (replace the `PATH_TO_JAVAFX_LIB` value):

```powershell
$javaFiles = Get-ChildItem java_version/src/main/java -Recurse -Filter *.java | ForEach-Object FullName
javac --module-path "PATH_TO_JAVAFX_LIB" --add-modules javafx.controls,javafx.graphics $javaFiles
java --module-path "PATH_TO_JAVAFX_LIB" --add-modules javafx.controls,javafx.graphics -cp java_version/src/main/java smartcity.core.SmartCityFxApp
```

## Notes

- All CSV data files are read from the workspace root directory.
- The demo prints results for all required project components in one run.
- Some emergency routes can return no path (infinite cost) if the graph has no reachable route to a medical facility for that source under current connections.

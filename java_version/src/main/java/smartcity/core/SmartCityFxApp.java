package smartcity.core;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import smartcity.model.PathResult;
import smartcity.model.Road;

public class SmartCityFxApp extends Application {

    private SmartCityOptimizer optimizer;

    private final ComboBox<String> sourceBox = new ComboBox<>();
    private final ComboBox<String> targetBox = new ComboBox<>();
    private final ComboBox<String> periodBox = new ComboBox<>();
    private final TextField busesField = new TextField("40");
    private final TextField trainsField = new TextField("15");
    private final TextField budgetField = new TextField("900");
    private final TextArea outputArea = new TextArea();
    private final TextArea guideArea = new TextArea();
    private final Label statusLabel = new Label("Ready");
    private final Label mstCardValue = new Label("N/A");
    private final Label distanceCardValue = new Label("N/A");
    private final Label emergencyCardValue = new Label("N/A");
    private final Label transitCardValue = new Label("N/A");
    private final Label maintenanceCardValue = new Label("N/A");
    private final Label cacheCardValue = new Label("hits=0 misses=0");
    private final Map<String, Double> chartMetrics = new LinkedHashMap<>();
    private final XYChart.Series<String, Number> insightsSeries = new XYChart.Series<>();
    private StackPane contentStack;
    private VBox resultsPane;
    private ScrollPane insightsPane;
    private VBox guidePane;
    private Label headerLabel;
    private Label headerHintLabel;

    @Override
    public void start(Stage stage) {
        String dataRootArg = getParameters().getRaw().isEmpty() ? "." : getParameters().getRaw().get(0);
        Path dataRoot = Paths.get(dataRootArg).toAbsolutePath().normalize();
        optimizer = new SmartCityOptimizer(SmartCityOptimizer.resolveDataRoot(dataRoot));

        stage.setTitle("Smart City Optimizer - Control Center");

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(14));
        root.getStyleClass().add("app-root");

        periodBox.getItems().addAll("morning", "afternoon", "evening", "night");
        periodBox.setValue("morning");
        busesField.setPromptText("e.g. 40");
        trainsField.setPromptText("e.g. 15");
        budgetField.setPromptText("e.g. 900");

        VBox leftPanel = new VBox(10);
        leftPanel.setPadding(new Insets(12));
        leftPanel.setPrefWidth(410);
        leftPanel.getStyleClass().add("panel-card");

        headerLabel = new Label("Smart City Operations Panel");
        headerLabel.getStyleClass().add("app-title");
        headerHintLabel = new Label(buildWelcomeText());
        headerHintLabel.getStyleClass().add("muted-text");

        GridPane routeGrid = new GridPane();
        routeGrid.setHgap(10);
        routeGrid.setVgap(8);
        routeGrid.add(new Label("Source Node"), 0, 0);
        routeGrid.add(sourceBox, 1, 0);
        routeGrid.add(new Label("Target Node"), 0, 1);
        routeGrid.add(targetBox, 1, 1);
        routeGrid.add(new Label("Traffic Period"), 0, 2);
        routeGrid.add(periodBox, 1, 2);

        GridPane planningGrid = new GridPane();
        planningGrid.setHgap(10);
        planningGrid.setVgap(8);
        planningGrid.add(new Label("Extra Buses"), 0, 0);
        planningGrid.add(busesField, 1, 0);
        planningGrid.add(new Label("Extra Trains"), 0, 1);
        planningGrid.add(trainsField, 1, 1);
        planningGrid.add(new Label("Maintenance Budget"), 0, 2);
        planningGrid.add(budgetField, 1, 2);

        GridPane.setHgrow(sourceBox, Priority.ALWAYS);
        GridPane.setHgrow(targetBox, Priority.ALWAYS);
        GridPane.setHgrow(periodBox, Priority.ALWAYS);
        GridPane.setHgrow(busesField, Priority.ALWAYS);
        GridPane.setHgrow(trainsField, Priority.ALWAYS);
        GridPane.setHgrow(budgetField, Priority.ALWAYS);

        Button loadButton = new Button("Load Data");
        Button mstButton = new Button("Run Infrastructure MST");
        Button routeButton = new Button("Run Shortest Paths");
        Button emergencyButton = new Button("Emergency Route");
        Button transitButton = new Button("Run Transit DP");
        Button maintenanceButton = new Button("Run Maintenance DP");
        Button signalButton = new Button("Greedy Signals");
        Button preemptionButton = new Button("Emergency Preemption");
        Button demoButton = new Button("Run Full Scenario");
        Button clearButton = new Button("Clear Output");

        setTooltip(loadButton, "Load CSV data and populate the dropdowns.");
        setTooltip(mstButton, "Build the infrastructure network using the modified MST logic.");
        setTooltip(routeButton, "Compare shortest distance and time-aware routes.");
        setTooltip(emergencyButton, "Find the nearest medical route.");
        setTooltip(transitButton, "Allocate extra buses and trains with dynamic programming.");
        setTooltip(maintenanceButton, "Choose maintenance projects within budget.");
        setTooltip(signalButton, "Assign signal timings for busy intersections.");
        setTooltip(preemptionButton, "Rank intersections for emergency preemption.");
        setTooltip(demoButton, "Run every algorithm in sequence.");
        setTooltip(clearButton, "Clear the results output.");
        setTooltip(sourceBox, "Select the starting node.");
        setTooltip(targetBox, "Select the destination node.");
        setTooltip(periodBox, "Choose the traffic period.");
        setTooltip(busesField, "Extra buses available.");
        setTooltip(trainsField, "Extra trains available.");
        setTooltip(budgetField, "Maintenance budget in million EGP.");

        loadButton.setMaxWidth(Double.MAX_VALUE);
        mstButton.setMaxWidth(Double.MAX_VALUE);
        routeButton.setMaxWidth(Double.MAX_VALUE);
        emergencyButton.setMaxWidth(Double.MAX_VALUE);
        transitButton.setMaxWidth(Double.MAX_VALUE);
        maintenanceButton.setMaxWidth(Double.MAX_VALUE);
        signalButton.setMaxWidth(Double.MAX_VALUE);
        preemptionButton.setMaxWidth(Double.MAX_VALUE);
        demoButton.setMaxWidth(Double.MAX_VALUE);
        clearButton.setMaxWidth(Double.MAX_VALUE);

        VBox actions = new VBox(8,
                loadButton,
                mstButton,
                routeButton,
                emergencyButton,
                transitButton,
                maintenanceButton,
                signalButton,
                preemptionButton,
            demoButton,
            clearButton);

        Label routeSection = new Label("Routing Inputs");
        routeSection.getStyleClass().add("section-title");
        Label planningSection = new Label("Planning Inputs");
        planningSection.getStyleClass().add("section-title");
        Label actionSection = new Label("Actions");
        actionSection.getStyleClass().add("section-title");

        leftPanel.getChildren().addAll(
            headerLabel,
            headerHintLabel,
            new Separator(),
            routeSection,
            routeGrid,
            new Separator(),
            planningSection,
            planningGrid,
            new Separator(),
            actionSection,
            actions);

        outputArea.setEditable(false);
        outputArea.setWrapText(true);
        outputArea.getStyleClass().add("output-area");

        guideArea.setEditable(false);
        guideArea.setWrapText(true);
        guideArea.getStyleClass().add("output-area");
        guideArea.setText(buildGuideText());

        VBox cardsContainer = new VBox(10);
        cardsContainer.setPadding(new Insets(12));

        GridPane cardsGrid = new GridPane();
        cardsGrid.setHgap(10);
        cardsGrid.setVgap(10);
        cardsGrid.add(createMetricCard("MST Cost (M EGP)", mstCardValue, "#dcfce7", "#166534"), 0, 0);
        cardsGrid.add(createMetricCard("Best Distance", distanceCardValue, "#dbeafe", "#1d4ed8"), 1, 0);
        cardsGrid.add(createMetricCard("Emergency Time", emergencyCardValue, "#fee2e2", "#b91c1c"), 0, 1);
        cardsGrid.add(createMetricCard("Transit Gain", transitCardValue, "#fef3c7", "#b45309"), 1, 1);
        cardsGrid.add(createMetricCard("Maintenance Benefit", maintenanceCardValue, "#e0e7ff", "#4338ca"), 0, 2);
        cardsGrid.add(createMetricCard("Memoization", cacheCardValue, "#cffafe", "#0f766e"), 1, 2);

        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Metric");
        yAxis.setLabel("Value");
        BarChart<String, Number> insightsChart = new BarChart<>(xAxis, yAxis);
        insightsChart.setLegendVisible(false);
        insightsChart.setAnimated(false);
        insightsChart.setTitle("Scenario Snapshot");
        insightsChart.setPrefHeight(320);
        insightsSeries.setName("Current");
        insightsChart.getData().add(insightsSeries);
        initializeMetricStore();
        refreshChart();

        Label insightsHint = new Label("Cards and chart update each time you run an action.");
        insightsHint.getStyleClass().add("muted-text");
        cardsContainer.getChildren().addAll(cardsGrid, insightsHint, insightsChart);
        insightsPane = new ScrollPane(cardsContainer);
        insightsPane.setFitToWidth(true);
        insightsPane.getStyleClass().add("transparent-scroll");

        resultsPane = new VBox(10, outputArea);
        resultsPane.setPadding(new Insets(10));
        resultsPane.getStyleClass().add("panel-card");

        guidePane = new VBox(10, guideArea);
        guidePane.setPadding(new Insets(10));
        guidePane.getStyleClass().add("panel-card");

        insightsPane = new ScrollPane(cardsContainer);
        insightsPane.setFitToWidth(true);
        insightsPane.getStyleClass().add("transparent-scroll");

        contentStack = new StackPane(resultsPane, insightsPane, guidePane);
        showContent(resultsPane);

        VBox navRail = new VBox(10);
        navRail.setPadding(new Insets(12));
        navRail.setPrefWidth(170);
        navRail.getStyleClass().add("panel-card");
        navRail.getChildren().addAll(
            new Label("Navigate"),
            navButton("Overview", () -> showContent(resultsPane)),
            navButton("Insights", () -> showContent(insightsPane)),
            navButton("Help", () -> showContent(guidePane)),
            navButton("Results", () -> showContent(resultsPane)));

        HBox statusBar = new HBox(10);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(8, 12, 8, 12));
        statusBar.getStyleClass().add("status-bar");
        Label statusPrefix = new Label("Status:");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        statusLabel.getStyleClass().add("status-text");
        Label tipLabel = new Label("Tip: Start with Load Data, then Run Full Scenario.");
        tipLabel.getStyleClass().add("muted-text");
        statusBar.getChildren().addAll(statusPrefix, statusLabel, spacer, tipLabel);

        HBox mainContent = new HBox(12, navRail, leftPanel, contentStack);
        HBox.setHgrow(contentStack, Priority.ALWAYS);
        HBox.setHgrow(leftPanel, Priority.NEVER);

        root.setCenter(mainContent);
        root.setBottom(statusBar);

        loadButton.getStyleClass().add("primary-button");
        demoButton.getStyleClass().add("success-button");

        loadButton.setOnAction(e -> loadData());
        mstButton.setOnAction(e -> runMst());
        routeButton.setOnAction(e -> runShortestPaths());
        emergencyButton.setOnAction(e -> runEmergencyRoute());
        transitButton.setOnAction(e -> runTransitDp());
        maintenanceButton.setOnAction(e -> runMaintenanceDp());
        signalButton.setOnAction(e -> runSignals());
        preemptionButton.setOnAction(e -> runPreemption());
        demoButton.setOnAction(e -> runAll());
        clearButton.setOnAction(e -> {
            outputArea.clear();
            setStatus("Output cleared");
        });

        Scene scene = new Scene(root, 1440, 800);
        scene.getStylesheets().add(getClass().getResource("/smartcity/ui/smartcity-dashboard.css").toExternalForm());
        stage.setScene(scene);
        stage.show();

        loadData();
    }

        private String buildGuideText() {
        return "Smart City Optimizer: How This UI Works\n\n"
            + "1) Load Data\n"
            + "- Reads CSV files from the project path.\n"
            + "- Populates source and target node dropdowns.\n\n"
            + "2) Set Inputs\n"
            + "- Routing Inputs: Source, Target, Traffic Period.\n"
            + "- Planning Inputs: Extra buses, extra trains, maintenance budget.\n\n"
            + "3) Run Algorithms\n"
            + "- Run Infrastructure MST: chooses a cost-effective network skeleton.\n"
            + "- Run Shortest Paths: compares distance-only and congestion-aware routes.\n"
            + "- Emergency Route: finds nearest medical path using A*.\n"
            + "- Run Transit DP: allocates extra buses/trains for best added capacity.\n"
            + "- Run Maintenance DP: selects repairs within budget for maximum benefit.\n"
            + "- Greedy Signals: assigns green times by flow pressure.\n"
            + "- Emergency Preemption: ranks intersections for ambulance priority.\n"
            + "- Run Full Scenario: executes all modules in one click.\n\n"
            + "4) Read Results\n"
            + "- Open the Results tab for detailed output logs.\n"
                + "- Open the Insights tab for KPI cards and chart visual summary.\n"
            + "- Status bar shows app state and basic guidance.\n\n"
            + "Notes\n"
            + "- Shortest path calls are memoized, so repeated queries are faster.\n"
            + "- If an input is missing, the app shows a friendly warning in Results.";
        }

    private void loadData() {
        try {
            setStatus("Loading data...");
            optimizer.initialize();
            List<String> nodeIds = optimizer.getNodeIds();
            sourceBox.getItems().setAll(nodeIds);
            targetBox.getItems().setAll(nodeIds);
            if (!nodeIds.isEmpty()) {
                sourceBox.setValue(nodeIds.get(0));
                targetBox.setValue(nodeIds.get(Math.min(1, nodeIds.size() - 1)));
            }
            append("Data loaded from: " + optimizerPath());
            append("Nodes available: " + nodeIds.size());
            setStatus("Data loaded: " + nodeIds.size() + " nodes available");
        } catch (Exception ex) {
            showError("Failed to load data", ex);
        }
    }

    private String optimizerPath() {
        return Paths.get(getParameters().getRaw().isEmpty() ? "." : getParameters().getRaw().get(0))
                .toAbsolutePath()
                .normalize()
                .toString();
    }

    private void runMst() {
        try {
            setStatus("Running infrastructure MST...");
            List<Road> mst = optimizer.computeMst();
            double mstCost = optimizer.estimateMstCost(mst);
            append("\n[Infrastructure MST]");
            append("Selected edges: " + mst.size());
            append(String.format(Locale.US, "Estimated total cost: %.2f million EGP", mstCost));
            for (int i = 0; i < Math.min(10, mst.size()); i++) {
                Road r = mst.get(i);
                append(String.format(Locale.US, "- %s <-> %s (%s, %.1f km)", r.from, r.to, (r.isNew ? "NEW" : "EXISTING"), r.distance));
            }
            mstCardValue.setText(String.format(Locale.US, "%.2f", mstCost));
            updateMetric("MST Cost", mstCost);
            setStatus("MST complete");
        } catch (Exception ex) {
            showError("MST execution failed", ex);
        }
    }

    private void runShortestPaths() {
        try {
            setStatus("Running shortest-path analysis...");
            String source = sourceBox.getValue();
            String target = targetBox.getValue();
            String period = periodBox.getValue();
            if (source == null || target == null || period == null) {
                append("Pick source, target, and period first.");
                setStatus("Missing routing inputs");
                return;
            }
            PathResult d = optimizer.shortestDistanceMemo(source, target);
            PathResult td = optimizer.shortestTimeMemo(source, target, period);
            append("\n[Shortest Paths]");
            append(String.format(Locale.US, "Distance %s -> %s: %.2f via %s", source, target, d.cost, d.path));
            append(String.format(Locale.US, "Time-dependent (%s): %.2f via %s", period, td.cost, td.path));
            append(String.format(Locale.US,
                    "Cache: hits=%d misses=%d entries=%d",
                    optimizer.getCacheHits(),
                    optimizer.getCacheMisses(),
                    optimizer.getCacheEntries()));

            if (Double.isFinite(d.cost)) {
                distanceCardValue.setText(String.format(Locale.US, "%.2f", d.cost));
                updateMetric("Distance", d.cost);
            }
            cacheCardValue.setText(String.format(Locale.US, "hits=%d misses=%d", optimizer.getCacheHits(), optimizer.getCacheMisses()));
            updateMetric("Cache Hits", optimizer.getCacheHits());
            setStatus("Shortest paths complete");
        } catch (Exception ex) {
            showError("Shortest path execution failed", ex);
        }
    }

    private void runEmergencyRoute() {
        try {
            setStatus("Finding emergency route...");
            String source = sourceBox.getValue();
            String period = periodBox.getValue();
            if (source == null || period == null) {
                append("Pick source and period first.");
                setStatus("Missing emergency route inputs");
                return;
            }
            PathResult pr = optimizer.nearestMedical(source, period);
            append("\n[Emergency Route]");
            append(String.format(Locale.US, "From %s to nearest medical (%s): %.2f via %s", source, period, pr.cost, pr.path));
            if (Double.isFinite(pr.cost)) {
                emergencyCardValue.setText(String.format(Locale.US, "%.2f", pr.cost));
                updateMetric("Emergency", pr.cost);
            } else {
                emergencyCardValue.setText("No route");
                updateMetric("Emergency", 0.0);
            }
            setStatus("Emergency route complete");
        } catch (Exception ex) {
            showError("Emergency route execution failed", ex);
        }
    }

    private void runTransitDp() {
        try {
            setStatus("Running transit DP...");
            Integer buses = parsePositiveInt(busesField.getText(), "Extra Buses");
            Integer trains = parsePositiveInt(trainsField.getText(), "Extra Trains");
            if (buses == null || trains == null) {
                setStatus("Invalid transit DP inputs");
                return;
            }
            Map<String, Object> result = optimizer.optimizeTransitDp(buses, trains);
            append("\n[Transit Optimization - DP]");
            append("Additional bus capacity: " + result.get("addBusCapacity"));
            append("Additional metro capacity: " + result.get("addMetroCapacity"));
            append("Bus allocation: " + result.get("busAlloc"));
            append("Metro allocation: " + result.get("metroAlloc"));
            int busGain = ((Number) result.get("addBusCapacity")).intValue();
            int metroGain = ((Number) result.get("addMetroCapacity")).intValue();
            transitCardValue.setText(String.valueOf(busGain + metroGain));
            updateMetric("Transit Gain", busGain + metroGain);
            setStatus("Transit DP complete");
        } catch (Exception ex) {
            showError("Transit DP execution failed", ex);
        }
    }

    private void runMaintenanceDp() {
        try {
            setStatus("Running maintenance DP...");
            Integer budget = parsePositiveInt(budgetField.getText(), "Maintenance Budget");
            if (budget == null) {
                setStatus("Invalid maintenance input");
                return;
            }
            Map<String, Object> result = optimizer.optimizeMaintenanceDp(budget);
            append("\n[Maintenance Optimization - DP]");
            append("Used budget: " + result.get("used"));
            append("Benefit score: " + result.get("benefit"));
            append("Selected roads: " + result.get("selected"));
            int benefit = ((Number) result.get("benefit")).intValue();
            maintenanceCardValue.setText(String.valueOf(benefit));
            updateMetric("Maintenance", benefit);
            setStatus("Maintenance DP complete");
        } catch (Exception ex) {
            showError("Maintenance DP execution failed", ex);
        }
    }

    private void runSignals() {
        try {
            setStatus("Running greedy signal optimization...");
            String period = periodBox.getValue();
            append("\n[Greedy Signal Optimization] period=" + period);
            for (String line : optimizer.greedySignals(period)) {
                append("- " + line);
            }
            setStatus("Signal optimization complete");
        } catch (Exception ex) {
            showError("Signal optimization execution failed", ex);
        }
    }

    private void runPreemption() {
        try {
            setStatus("Ranking emergency preemption nodes...");
            String period = periodBox.getValue();
            append("\n[Emergency Preemption Priority] period=" + period);
            for (String line : optimizer.emergencyPreemption(period)) {
                append("- " + line);
            }
            setStatus("Emergency preemption complete");
        } catch (Exception ex) {
            showError("Emergency preemption execution failed", ex);
        }
    }

    private void runAll() {
        setStatus("Running full scenario...");
        runMst();
        runShortestPaths();
        runEmergencyRoute();
        runTransitDp();
        runMaintenanceDp();
        runSignals();
        runPreemption();
        setStatus("Full scenario completed");
    }

    private Integer parsePositiveInt(String text, String fieldName) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value < 0) {
                append(fieldName + " must be >= 0.");
                return null;
            }
            return value;
        } catch (Exception ignored) {
            append(fieldName + " must be a valid whole number.");
            return null;
        }
    }

    private void append(String line) {
        outputArea.appendText(line + System.lineSeparator());
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
    }

    private String buildWelcomeText() {
        int hour = LocalTime.now().getHour();
        String greeting = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        return greeting + ". Use the nav rail for sections, the left panel for inputs, and the tabs for outputs.";
    }

    private void setTooltip(javafx.scene.Node node, String text) {
        Tooltip.install(node, new Tooltip(text));
    }

    private void showContent(javafx.scene.Node node) {
        for (javafx.scene.Node child : contentStack.getChildren()) {
            child.setVisible(child == node);
            child.setManaged(child == node);
        }
    }

    private Button navButton(String text, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(e -> action.run());
        return button;
    }

    private VBox createMetricCard(String title, Label value, String background, String accent) {
        Label heading = new Label(title);
        heading.getStyleClass().add("metric-title");
        value.getStyleClass().add("metric-value");
        value.setStyle("-fx-text-fill: " + accent + ";");
        VBox card = new VBox(6, heading, value);
        card.setPadding(new Insets(10));
        card.setMinWidth(260);
        card.getStyleClass().add("metric-card");
        card.setStyle("-fx-background-color: " + background + ";");
        return card;
    }

    private void initializeMetricStore() {
        chartMetrics.put("MST Cost", 0.0);
        chartMetrics.put("Distance", 0.0);
        chartMetrics.put("Emergency", 0.0);
        chartMetrics.put("Transit Gain", 0.0);
        chartMetrics.put("Maintenance", 0.0);
        chartMetrics.put("Cache Hits", 0.0);
    }

    private void updateMetric(String name, double value) {
        chartMetrics.put(name, Math.max(0.0, value));
        refreshChart();
    }

    private void refreshChart() {
        insightsSeries.getData().clear();
        for (Map.Entry<String, Double> e : chartMetrics.entrySet()) {
            insightsSeries.getData().add(new XYChart.Data<>(e.getKey(), e.getValue()));
        }
    }

    private void showError(String title, Exception ex) {
        setStatus("Error: " + title);
        append("\n[ERROR] " + title + ": " + ex.getMessage());
    }

    public static void main(String[] args) {
        launch(args);
    }
}

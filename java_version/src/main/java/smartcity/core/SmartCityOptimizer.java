package smartcity.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import smartcity.model.Node;
import smartcity.model.PathResult;
import smartcity.model.Road;
import smartcity.util.Memoizer;
import smartcity.util.UnionFind;
import smartcity.util.WeightFunction;

public class SmartCityOptimizer {

    private final Path dataRoot;
    private final Map<String, Node> nodes = new HashMap<>();
    private final Map<String, String> facilityTypes = new HashMap<>();
    private final List<Road> existingRoads = new ArrayList<>();
    private final List<Road> potentialRoads = new ArrayList<>();
    private final List<Road> allRoads = new ArrayList<>();
    private final Map<String, List<Road>> graph = new HashMap<>();
    private final Map<String, Map<String, Integer>> traffic = new HashMap<>();
    private final List<Map<String, String>> busRoutes = new ArrayList<>();
    private final List<Map<String, String>> metroLines = new ArrayList<>();
    private final Memoizer memoizer = new Memoizer();
    private boolean dataLoaded = false;

    public SmartCityOptimizer(Path dataRoot) {
        this.dataRoot = dataRoot;
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        SmartCityOptimizer app = new SmartCityOptimizer(resolveDataRoot(root));
        app.initialize();
        app.runDemo();
    }

    public static Path resolveDataRoot(Path base) {
        List<Path> candidates = List.of(
                base,
                base.resolve("java_version/src/main/resources/data"),
                base.resolve("java_version/src/resources/data"),
                base.resolve("src/main/resources/data"),
                base.resolve("src/resources/data")
        );
        for (Path candidate : candidates) {
            if (Files.exists(candidate.resolve("bus_routes.csv"))) {
                return candidate;
            }
        }
        return base;
    }


    public void initialize() throws IOException {
        if (dataLoaded) {
            return;
        }
        loadData();
        dataLoaded = true;
    }

    public List<String> getNodeIds() {
        List<String> ids = new ArrayList<>(nodes.keySet());
        ids.sort(String::compareTo);
        return ids;
    }

    public int getCacheHits() {
        return memoizer.hits;
    }

    public int getCacheMisses() {
        return memoizer.misses;
    }

    public int getCacheEntries() {
        return memoizer.cache.size();
    }

    void loadData() throws IOException {
        nodes.clear();
        facilityTypes.clear();
        existingRoads.clear();
        potentialRoads.clear();
        allRoads.clear();
        graph.clear();
        traffic.clear();
        busRoutes.clear();
        metroLines.clear();
        memoizer.cache.clear();
        memoizer.hits = 0;
        memoizer.misses = 0;

        loadNeighborhoods();
        loadFacilities();
        loadRoads();
        loadTraffic();
        busRoutes.addAll(readCsv("bus_routes.csv"));
        metroLines.addAll(readCsv("metro_lines.csv"));
    }

    List<Map<String, String>> readCsv(String fileName) throws IOException {
        List<Map<String, String>> rows = new ArrayList<>();
        try (BufferedReader br = Files.newBufferedReader(dataRoot.resolve(fileName))) {
            String headerLine = br.readLine();
            if (headerLine == null) {
                return rows;
            }
            List<String> headers = parseCsvLine(headerLine);
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                List<String> cols = parseCsvLine(line);
                Map<String, String> row = new LinkedHashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    String value = i < cols.size() ? cols.get(i) : "";
                    row.put(headers.get(i), value);
                }
                rows.add(row);
            }
        }
        return rows;
    }

    List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                fields.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        fields.add(cur.toString().trim());
        return fields;
    }

    void addGraphRoad(Road r) {
        graph.computeIfAbsent(r.from, k -> new ArrayList<>()).add(r);
    }

    void loadNeighborhoods() throws IOException {
        for (Map<String, String> row : readCsv("neighborhoods.csv")) {
            Node n = new Node(
                    row.get("ID"),
                    row.get("Name"),
                    row.get("Type"),
                    Double.parseDouble(row.get("X_Coordinate")),
                    Double.parseDouble(row.get("Y_Coordinate")),
                    Integer.parseInt(row.get("Population"))
            );
            nodes.put(n.id, n);
        }
    }

    void loadFacilities() throws IOException {
        for (Map<String, String> row : readCsv("facilities.csv")) {
            Node n = new Node(
                    row.get("ID"),
                    row.get("Name"),
                    row.get("Type"),
                    Double.parseDouble(row.get("X_Coordinate")),
                    Double.parseDouble(row.get("Y_Coordinate")),
                    0
            );
            nodes.put(n.id, n);
            facilityTypes.put(n.id, n.type);
        }
    }

    void loadRoads() throws IOException {
        for (Map<String, String> row : readCsv("existing_roads.csv")) {
            Road r = new Road(
                    row.get("FromID"),
                    row.get("ToID"),
                    Double.parseDouble(row.get("Distance_km")),
                    (int) Double.parseDouble(row.get("Capacity_veh_per_hour")),
                    Double.parseDouble(row.get("Condition_1_to_10")),
                    0.0,
                    false
            );
            existingRoads.add(r);
            allRoads.add(r);
            addGraphRoad(r);
            addGraphRoad(new Road(r.to, r.from, r.distance, r.capacity, r.condition, 0.0, false));
        }

        for (Map<String, String> row : readCsv("potential_new_roads.csv")) {
            Road r = new Road(
                    row.get("FromID"),
                    row.get("ToID"),
                    Double.parseDouble(row.get("Distance_km")),
                    (int) Double.parseDouble(row.get("Estimated_Capacity_veh_per_hour")),
                    8.0,
                    Double.parseDouble(row.get("Construction_Cost_Million_EGP")),
                    true
            );
            potentialRoads.add(r);
            allRoads.add(r);
            addGraphRoad(r);
            addGraphRoad(new Road(r.to, r.from, r.distance, r.capacity, r.condition, r.constructionCost, true));
        }
    }

    void loadTraffic() throws IOException {
        for (Map<String, String> row : readCsv("traffic_flow.csv")) {
            Map<String, Integer> flow = new HashMap<>();
            flow.put("morning", (int) Double.parseDouble(row.get("Morning_Peak_veh_per_h")));
            flow.put("afternoon", (int) Double.parseDouble(row.get("Afternoon_veh_per_h")));
            flow.put("evening", (int) Double.parseDouble(row.get("Evening_Peak_veh_per_h")));
            flow.put("night", (int) Double.parseDouble(row.get("Night_veh_per_h")));
            traffic.put(row.get("RoadID"), flow);
        }
    }

    double modifiedMstWeight(Road r) {
        Node a = nodes.get(r.from);
        Node b = nodes.get(r.to);
        int pop = (a == null ? 0 : a.population) + (b == null ? 0 : b.population);
        double popBonus = Math.min(2.2, pop / 600000.0);

        Set<String> critical = Set.of("Medical", "Government", "Airport", "Transit Hub");
        double criticalBonus = 0.0;
        if (facilityTypes.containsKey(r.from) && critical.contains(facilityTypes.get(r.from))) {
            criticalBonus += 1.2;
        }
        if (facilityTypes.containsKey(r.to) && critical.contains(facilityTypes.get(r.to))) {
            criticalBonus += 1.2;
        }

        double newCost = r.isNew ? r.constructionCost / 140.0 : 0.0;
        return r.distance + newCost - popBonus - criticalBonus;
    }

    List<Road> computeMst() {
        Set<String> allNodes = new HashSet<>(graph.keySet());
        UnionFind uf = new UnionFind(allNodes);
        List<Road> sorted = new ArrayList<>(allRoads);
        sorted.sort(Comparator.comparingDouble(this::modifiedMstWeight));

        List<Road> chosen = new ArrayList<>();
        for (Road r : sorted) {
            if (uf.union(r.from, r.to)) {
                chosen.add(r);
            }
        }

        Map<String, Integer> degree = new HashMap<>();
        for (Road r : chosen) {
            degree.put(r.from, degree.getOrDefault(r.from, 0) + 1);
            degree.put(r.to, degree.getOrDefault(r.to, 0) + 1);
        }

        Set<String> critical = Set.of("Medical", "Government", "Airport", "Transit Hub");
        for (Map.Entry<String, String> e : facilityTypes.entrySet()) {
            if (!critical.contains(e.getValue())) {
                continue;
            }
            if (degree.getOrDefault(e.getKey(), 0) > 0) {
                continue;
            }
            Road best = null;
            for (Road r : allRoads) {
                if (r.from.equals(e.getKey()) || r.to.equals(e.getKey())) {
                    if (best == null || modifiedMstWeight(r) < modifiedMstWeight(best)) {
                        best = r;
                    }
                }
            }
            if (best != null) {
                chosen.add(best);
                degree.put(best.from, degree.getOrDefault(best.from, 0) + 1);
                degree.put(best.to, degree.getOrDefault(best.to, 0) + 1);
            }
        }
        return chosen;
    }

    double estimateMstCost(List<Road> edges) {
        double total = 0.0;
        for (Road r : edges) {
            total += r.distance * 12.0;
            if (r.isNew) {
                total += r.constructionCost;
            }
        }
        return total;
    }

    PathResult dijkstra(String source, String target, WeightFunction wf) {
        Map<String, Double> dist = new HashMap<>();
        Map<String, String> prev = new HashMap<>();

        PriorityQueue<String> pq = new PriorityQueue<>(Comparator.comparingDouble(dist::get));
        dist.put(source, 0.0);
        pq.add(source);

        while (!pq.isEmpty()) {
            String u = pq.poll();
            if (u.equals(target)) {
                break;
            }
            for (Road r : graph.getOrDefault(u, Collections.emptyList())) {
                String v = r.to;
                double nd = dist.get(u) + wf.weight(r);
                if (nd < dist.getOrDefault(v, Double.POSITIVE_INFINITY)) {
                    dist.put(v, nd);
                    prev.put(v, u);
                    if (pq.contains(v)) {
                        pq.remove(v);
                    }
                    pq.add(v);
                }
            }
        }

        if (!dist.containsKey(target)) {
            return new PathResult(Double.POSITIVE_INFINITY, new ArrayList<>());
        }

        List<String> path = new ArrayList<>();
        String cur = target;
        while (cur != null) {
            path.add(cur);
            cur = prev.get(cur);
        }
        Collections.reverse(path);
        return new PathResult(dist.get(target), path);
    }

    double euclideanKm(String a, String b) {
        Node na = nodes.get(a);
        Node nb = nodes.get(b);
        if (na == null || nb == null) {
            return 0.0;
        }
        return Math.sqrt(Math.pow(na.x - nb.x, 2) + Math.pow(na.y - nb.y, 2)) * 111.0;
    }

    int roadFlow(Road r, String period) {
        Map<String, Integer> f = traffic.get(r.key());
        if (f == null) {
            return (int) (r.capacity * 0.6);
        }
        return f.getOrDefault(period, 0);
    }

    double timeDependentCost(Road r, String period) {
        double ratio = roadFlow(r, period) / Math.max(1.0, r.capacity);
        double congestion = 1.0 + Math.max(0.0, ratio - 0.75) * 1.8;
        double conditionPenalty = 1.0 + Math.max(0.0, (7.0 - r.condition) / 20.0);
        return r.distance * congestion * conditionPenalty;
    }

    PathResult aStar(String source, String target, String period) {
        Map<String, Double> g = new HashMap<>();
        Map<String, String> prev = new HashMap<>();

        PriorityQueue<String> open = new PriorityQueue<>(Comparator.comparingDouble(v -> g.get(v) + euclideanKm(v, target) / 35.0));
        g.put(source, 0.0);
        open.add(source);

        while (!open.isEmpty()) {
            String u = open.poll();
            if (u.equals(target)) {
                break;
            }
            for (Road r : graph.getOrDefault(u, Collections.emptyList())) {
                String v = r.to;
                double ng = g.get(u) + timeDependentCost(r, period);
                if (ng < g.getOrDefault(v, Double.POSITIVE_INFINITY)) {
                    g.put(v, ng);
                    prev.put(v, u);
                    if (open.contains(v)) {
                        open.remove(v);
                    }
                    open.add(v);
                }
            }
        }

        if (!g.containsKey(target)) {
            return new PathResult(Double.POSITIVE_INFINITY, new ArrayList<>());
        }

        List<String> path = new ArrayList<>();
        String cur = target;
        while (cur != null) {
            path.add(cur);
            cur = prev.get(cur);
        }
        Collections.reverse(path);
        return new PathResult(g.get(target), path);
    }

    PathResult shortestDistanceMemo(String source, String target) {
        String key = source + "|" + target + "|distance|dijkstra";
        return memoizer.getOrCompute(key, () -> dijkstra(source, target, r -> r.distance));
    }

    PathResult shortestTimeMemo(String source, String target, String period) {
        String key = source + "|" + target + "|" + period + "|time_dijkstra";
        return memoizer.getOrCompute(key, () -> dijkstra(source, target, r -> timeDependentCost(r, period)));
    }

    PathResult nearestMedical(String source, String period) {
        PathResult best = null;
        for (Map.Entry<String, String> e : facilityTypes.entrySet()) {
            if (!"Medical".equals(e.getValue())) {
                continue;
            }
            PathResult pr = aStar(source, e.getKey(), period);
            if (best == null || pr.cost < best.cost) {
                best = pr;
            }
        }
        return best == null ? new PathResult(Double.POSITIVE_INFINITY, new ArrayList<>()) : best;
    }

    Map<String, Object> optimizeTransitDp(int extraBuses, int extraTrains) {
        List<List<int[]>> busOptions = new ArrayList<>();
        for (Map<String, String> route : busRoutes) {
            int baseBuses = Integer.parseInt(route.get("Buses_Assigned"));
            int basePass = Integer.parseInt(route.get("Daily_Passengers"));
            int marginal = Math.max(600, basePass / Math.max(1, baseBuses));

            List<int[]> opts = new ArrayList<>();
            opts.add(new int[]{0, 0});
            for (int x = 1; x <= 8; x++) {
                int gain = 0;
                for (int i = 0; i < x; i++) {
                    gain += (int) Math.round(marginal * Math.pow(0.92, i));
                }
                opts.add(new int[]{x, gain});
            }
            busOptions.add(opts);
        }

        int[][] dpB = new int[busOptions.size() + 1][extraBuses + 1];
        int[][] choiceB = new int[busOptions.size() + 1][extraBuses + 1];
        for (int i = 0; i <= busOptions.size(); i++) {
            for (int b = 0; b <= extraBuses; b++) {
                dpB[i][b] = Integer.MIN_VALUE / 4;
            }
        }
        dpB[0][0] = 0;

        for (int i = 1; i <= busOptions.size(); i++) {
            for (int b = 0; b <= extraBuses; b++) {
                for (int[] opt : busOptions.get(i - 1)) {
                    int used = opt[0];
                    int gain = opt[1];
                    if (used <= b && dpB[i - 1][b - used] > Integer.MIN_VALUE / 8) {
                        int cand = dpB[i - 1][b - used] + gain;
                        if (cand > dpB[i][b]) {
                            dpB[i][b] = cand;
                            choiceB[i][b] = used;
                        }
                    }
                }
            }
        }

        int bestB = 0;
        for (int b = 1; b <= extraBuses; b++) {
            if (dpB[busOptions.size()][b] > dpB[busOptions.size()][bestB]) {
                bestB = b;
            }
        }
        Map<String, Integer> busAlloc = new LinkedHashMap<>();
        int curB = bestB;
        for (int i = busOptions.size(); i >= 1; i--) {
            int used = choiceB[i][curB];
            busAlloc.put(busRoutes.get(i - 1).get("RouteID"), used);
            curB -= used;
        }

        List<List<int[]>> metroOptions = new ArrayList<>();
        for (Map<String, String> line : metroLines) {
            int basePass = Integer.parseInt(line.get("Daily_Passengers"));
            int marginal = Math.max(8000, basePass / 30);
            List<int[]> opts = new ArrayList<>();
            opts.add(new int[]{0, 0});
            for (int x = 1; x <= 6; x++) {
                int gain = 0;
                for (int i = 0; i < x; i++) {
                    gain += (int) Math.round(marginal * Math.pow(0.90, i));
                }
                opts.add(new int[]{x, gain});
            }
            metroOptions.add(opts);
        }

        int[][] dpM = new int[metroOptions.size() + 1][extraTrains + 1];
        int[][] choiceM = new int[metroOptions.size() + 1][extraTrains + 1];
        for (int i = 0; i <= metroOptions.size(); i++) {
            for (int t = 0; t <= extraTrains; t++) {
                dpM[i][t] = Integer.MIN_VALUE / 4;
            }
        }
        dpM[0][0] = 0;

        for (int i = 1; i <= metroOptions.size(); i++) {
            for (int t = 0; t <= extraTrains; t++) {
                for (int[] opt : metroOptions.get(i - 1)) {
                    int used = opt[0];
                    int gain = opt[1];
                    if (used <= t && dpM[i - 1][t - used] > Integer.MIN_VALUE / 8) {
                        int cand = dpM[i - 1][t - used] + gain;
                        if (cand > dpM[i][t]) {
                            dpM[i][t] = cand;
                            choiceM[i][t] = used;
                        }
                    }
                }
            }
        }

        int bestT = 0;
        for (int t = 1; t <= extraTrains; t++) {
            if (dpM[metroOptions.size()][t] > dpM[metroOptions.size()][bestT]) {
                bestT = t;
            }
        }

        Map<String, Integer> metroAlloc = new LinkedHashMap<>();
        int curT = bestT;
        for (int i = metroOptions.size(); i >= 1; i--) {
            int used = choiceM[i][curT];
            metroAlloc.put(metroLines.get(i - 1).get("LineID"), used);
            curT -= used;
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("busAlloc", busAlloc);
        out.put("metroAlloc", metroAlloc);
        out.put("addBusCapacity", dpB[busOptions.size()][bestB]);
        out.put("addMetroCapacity", dpM[metroOptions.size()][bestT]);
        return out;
    }

    Map<String, Object> optimizeMaintenanceDp(int budget) {
        class Candidate {
            Road r;
            int cost;
            int benefit;

            Candidate(Road r, int cost, int benefit) {
                this.r = r;
                this.cost = cost;
                this.benefit = benefit;
            }
        }

        List<Candidate> cands = new ArrayList<>();
        for (Road r : existingRoads) {
            if (r.condition <= 7) {
                int cost = (int) Math.round(r.distance * (11 - r.condition) * 2.0);
                int benefit = (int) Math.round(r.capacity * (11 - r.condition) * 0.6);
                cands.add(new Candidate(r, cost, benefit));
            }
        }

        int n = cands.size();
        int[][] dp = new int[n + 1][budget + 1];
        boolean[][] take = new boolean[n + 1][budget + 1];

        for (int i = 1; i <= n; i++) {
            Candidate c = cands.get(i - 1);
            for (int b = 0; b <= budget; b++) {
                dp[i][b] = dp[i - 1][b];
                if (c.cost <= b) {
                    int cand = dp[i - 1][b - c.cost] + c.benefit;
                    if (cand > dp[i][b]) {
                        dp[i][b] = cand;
                        take[i][b] = true;
                    }
                }
            }
        }

        List<String> selected = new ArrayList<>();
        int b = budget;
        int used = 0;
        for (int i = n; i >= 1; i--) {
            if (take[i][b]) {
                Candidate c = cands.get(i - 1);
                selected.add(c.r.from + "-" + c.r.to + " (cost=" + c.cost + ", benefit=" + c.benefit + ")");
                b -= c.cost;
                used += c.cost;
            }
        }
        Collections.reverse(selected);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("selected", selected);
        out.put("used", used);
        out.put("benefit", dp[n][budget]);
        return out;
    }

    List<String> greedySignals(String period) {
        List<String> output = new ArrayList<>();

        class Entry {
            String node;
            int total;
            List<String> phases;

            Entry(String node, int total, List<String> phases) {
                this.node = node;
                this.total = total;
                this.phases = phases;
            }
        }

        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<String, List<Road>> e : graph.entrySet()) {
            if (e.getValue().size() < 3) {
                continue;
            }
            int total = 0;
            List<Road> incoming = e.getValue();
            for (Road r : incoming) {
                total += roadFlow(r, period);
            }
            if (total == 0) {
                continue;
            }

            incoming.sort((a, b) -> Integer.compare(roadFlow(b, period), roadFlow(a, period)));
            List<String> phases = new ArrayList<>();
            int cycle = 120;
            int limit = Math.min(4, incoming.size());
            for (int i = 0; i < limit; i++) {
                Road r = incoming.get(i);
                int flow = roadFlow(r, period);
                int green = Math.max(15, (int) Math.round(cycle * ((double) flow / total)));
                phases.add(r.from + "-" + r.to + "=" + green + "s");
            }
            entries.add(new Entry(e.getKey(), total, phases));
        }

        entries.sort((a, b) -> Integer.compare(b.total, a.total));
        for (int i = 0; i < Math.min(6, entries.size()); i++) {
            Entry x = entries.get(i);
            output.add("Intersection " + x.node + " totalFlow=" + x.total + " phases=" + x.phases);
        }
        return output;
    }

    List<String> emergencyPreemption(String period) {
        Map<String, Integer> freq = new HashMap<>();
        Map<String, Double> congestion = new HashMap<>();

        for (String node : nodes.keySet()) {
            if (facilityTypes.containsKey(node)) {
                continue;
            }
            PathResult pr = nearestMedical(node, period);
            if (pr.path.size() < 3) {
                continue;
            }
            for (int i = 1; i < pr.path.size() - 1; i++) {
                String mid = pr.path.get(i);
                freq.put(mid, freq.getOrDefault(mid, 0) + 1);
            }
        }

        for (Map.Entry<String, List<Road>> e : graph.entrySet()) {
            if (e.getValue().size() < 3) {
                continue;
            }
            double sum = 0.0;
            for (Road r : e.getValue()) {
                sum += roadFlow(r, period) / Math.max(1.0, r.capacity);
            }
            congestion.put(e.getKey(), sum / e.getValue().size());
        }

        class Score {
            String node;
            double score;

            Score(String node, double score) {
                this.node = node;
                this.score = score;
            }
        }

        List<Score> scores = new ArrayList<>();
        for (String node : congestion.keySet()) {
            double s = 2.0 * freq.getOrDefault(node, 0) + 10.0 * congestion.getOrDefault(node, 0.0);
            scores.add(new Score(node, s));
        }
        scores.sort((a, b) -> Double.compare(b.score, a.score));

        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(6, scores.size()); i++) {
            Score s = scores.get(i);
            out.add(String.format(Locale.US,
                    "%s score=%.2f freq=%d congestion=%.2f",
                    s.node,
                    s.score,
                    freq.getOrDefault(s.node, 0),
                    congestion.getOrDefault(s.node, 0.0)));
        }
        return out;
    }

    void runDemo() {
        System.out.println("=== Smart City Transportation Optimizer (Java) ===");
        System.out.println();

        List<Road> mst = computeMst();
        System.out.println("[1] Infrastructure Network Design (Modified Kruskal MST)");
        System.out.println("Selected edges: " + mst.size());
        System.out.printf(Locale.US, "Estimated total cost: %.2f million EGP%n", estimateMstCost(mst));
        for (int i = 0; i < Math.min(10, mst.size()); i++) {
            Road r = mst.get(i);
            System.out.printf(Locale.US, "  - %s <-> %s (%s, %.1f km)%n", r.from, r.to, (r.isNew ? "NEW" : "EXISTING"), r.distance);
        }
        System.out.println();

        String src = "7";
        String dst = "F2";
        PathResult d = shortestDistanceMemo(src, dst);
        PathResult td = shortestTimeMemo(src, dst, "morning");
        System.out.println("[2] Traffic Flow Optimization");
        System.out.printf(Locale.US, "Dijkstra shortest distance %s->%s: %.2f km via %s%n", src, dst, d.cost, d.path);
        System.out.printf(Locale.US, "Time-dependent shortest path (morning): %.2f weighted-km via %s%n", td.cost, td.path);
        System.out.println();

        String emergencySrc = "12";
        PathResult emergency = nearestMedical(emergencySrc, "evening");
        System.out.println("[3] Emergency Response Planning (A*)");
        System.out.printf(Locale.US, "Emergency route from %s to nearest medical: %.2f weighted-km via %s%n", emergencySrc, emergency.cost, emergency.path);
        System.out.println();

        Map<String, Object> schedule = optimizeTransitDp(40, 15);
        System.out.println("[4] Public Transit Optimization (Dynamic Programming)");
        System.out.println("Additional bus capacity estimate: " + schedule.get("addBusCapacity"));
        System.out.println("Additional metro capacity estimate: " + schedule.get("addMetroCapacity"));
        System.out.println("Bus allocation: " + schedule.get("busAlloc"));
        System.out.println("Metro allocation: " + schedule.get("metroAlloc"));
        System.out.println();

        Map<String, Object> maintenance = optimizeMaintenanceDp(900);
        System.out.println("[5] Road Maintenance Allocation (Dynamic Programming)");
        System.out.println("Used budget: " + maintenance.get("used") + " million EGP");
        System.out.println("Total benefit score: " + maintenance.get("benefit"));
        List<?> selected = (List<?>) maintenance.get("selected");
        for (int i = 0; i < Math.min(8, selected.size()); i++) {
            System.out.println("  - " + selected.get(i));
        }
        System.out.println();

        System.out.println("[6] Greedy Real-time Signal Optimization");
        for (String line : greedySignals("morning")) {
            System.out.println("  - " + line);
        }
        System.out.println();

        System.out.println("[7] Greedy Emergency Preemption Priority");
        for (String line : emergencyPreemption("morning")) {
            System.out.println("  - " + line);
        }
        System.out.println();

        shortestTimeMemo("7", "F2", "morning");
        shortestTimeMemo("7", "F2", "morning");
        System.out.println("[8] Memoization Effect");
        System.out.println("Route cache hits=" + memoizer.hits + ", misses=" + memoizer.misses + ", entries=" + memoizer.cache.size());
    }
}

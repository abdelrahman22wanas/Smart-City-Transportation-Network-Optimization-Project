package smartcity.model;

import java.util.List;

public class PathResult {
    public double cost;
    public List<String> path;

    public PathResult(double cost, List<String> path) {
        this.cost = cost;
        this.path = path;
    }
}

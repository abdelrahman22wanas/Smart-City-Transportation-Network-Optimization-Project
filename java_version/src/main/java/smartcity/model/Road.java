package smartcity.model;

public class Road {
    public String from;
    public String to;
    public double distance;
    public int capacity;
    public double condition;
    public double constructionCost;
    public boolean isNew;

    public Road(String from, String to, double distance, int capacity, double condition, double constructionCost, boolean isNew) {
        this.from = from;
        this.to = to;
        this.distance = distance;
        this.capacity = capacity;
        this.condition = condition;
        this.constructionCost = constructionCost;
        this.isNew = isNew;
    }

    public String key() {
        return from.compareTo(to) <= 0 ? from + "-" + to : to + "-" + from;
    }
}

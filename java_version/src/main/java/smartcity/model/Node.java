package smartcity.model;

public class Node {
    public String id;
    public String name;
    public String type;
    public double x;
    public double y;
    public int population;

    public Node(String id, String name, String type, double x, double y, int population) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.x = x;
        this.y = y;
        this.population = population;
    }
}

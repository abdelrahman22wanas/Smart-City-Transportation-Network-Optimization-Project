package smartcity.util;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class UnionFind {
    private final Map<String, String> parent = new HashMap<>();
    private final Map<String, Integer> rank = new HashMap<>();

    public UnionFind(Set<String> items) {
        for (String x : items) {
            parent.put(x, x);
            rank.put(x, 0);
        }
    }

    public String find(String x) {
        String p = parent.get(x);
        if (!p.equals(x)) {
            parent.put(x, find(p));
        }
        return parent.get(x);
    }

    public boolean union(String a, String b) {
        String ra = find(a);
        String rb = find(b);
        if (ra.equals(rb)) {
            return false;
        }
        int rra = rank.get(ra);
        int rrb = rank.get(rb);
        if (rra < rrb) {
            parent.put(ra, rb);
        } else if (rra > rrb) {
            parent.put(rb, ra);
        } else {
            parent.put(rb, ra);
            rank.put(ra, rra + 1);
        }
        return true;
    }
}

package smartcity.util;

import java.util.HashMap;
import java.util.Map;

import smartcity.model.PathResult;

public class Memoizer {
    public interface Provider {
        PathResult get();
    }

    public Map<String, PathResult> cache = new HashMap<>();
    public int hits = 0;
    public int misses = 0;

    public PathResult getOrCompute(String key, Provider provider) {
        if (cache.containsKey(key)) {
            hits++;
            return cache.get(key);
        }
        misses++;
        PathResult value = provider.get();
        cache.put(key, value);
        return value;
    }
}

package smartcity.util;

import smartcity.model.Road;

@FunctionalInterface
public interface WeightFunction {
    double weight(Road road);
}

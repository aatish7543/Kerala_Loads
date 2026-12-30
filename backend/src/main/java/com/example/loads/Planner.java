package com.example.loads;

import java.util.*;

/** Pricing and matching, ported from the browser planner. No framework dependencies. */
public final class Planner {
    public record Road(String from, String to, int km, int minutes, boolean ghat) {}
    public record Load(long id, String from, String to, double tonnes, int price, String body, String flag) {}
    public record Costs(double km, double hour, double halt, double detour, boolean rain) {}
    public record Leg(List<String> path, int km, double minutes, List<Load> loads, double net) {}
    public record Trip(String destination, Leg out, Leg back, int nights, double profit) {
        public List<Load> loads() {
            var all = new ArrayList<>(out.loads());
            all.addAll(back.loads());
            return all;
        }
    }
    /** Way home. profit is after running costs, extra is the gain over taking no new load. */
    public record Homeward(Leg back, double extra, double profit) {}
    private record Route(List<String> path, int km, double minutes) {}
    private record Slot(Load load, int i, int j) {}

    private final Map<String, Map<String, Road>> roads = new LinkedHashMap<>();
    private final Costs costs;
    private final Map<String, List<Route>> cache = new HashMap<>();

    public Planner(List<Road> list, Costs costs) {
        this.costs = costs;
        for (Road r : list) roads.computeIfAbsent(r.from(), k -> new LinkedHashMap<>()).put(r.to(), r);
    }

    /** Shortest km from every town to the target. */
    private Map<String, Integer> distancesTo(String target) {
        var dist = new HashMap<String, Integer>(Map.of(target, 0));
        var queue = new PriorityQueue<Map.Entry<String, Integer>>(Map.Entry.comparingByValue());
        queue.add(Map.entry(target, 0));
        while (!queue.isEmpty()) {
            var next = queue.poll();
            if (next.getValue() > dist.get(next.getKey())) continue;
            roads.forEach((from, edges) -> {
                Road r = edges.get(next.getKey());
                if (r == null) return;
                int d = next.getValue() + r.km();
                if (d < dist.getOrDefault(from, Integer.MAX_VALUE)) {
                    dist.put(from, d);
                    queue.add(Map.entry(from, d));
                }
            });
        }
        return dist;
    }

    public int km(String from, String to) {
        Integer d = distancesTo(to).get(from);
        if (d == null) throw new IllegalStateException("No road from " + from + " to " + to);
        return d;
    }

    public static int price(double tonnes, int km, double rate, double factor, int minimum) {
        return (int) Math.round(Math.max(minimum, tonnes * km * rate * factor) / 50) * 50;
    }

    private List<Route> routes(String a, String b) {
        return cache.computeIfAbsent(a + ">" + b, key -> {
            return find(a, b, costs.detour()).stream().limit(25).toList();
        });
    }

    /** Every route no longer than detour times the shortest, shortest first. */
    private List<Route> find(String a, String b, double detour) {
        var left = distancesTo(b);
        var found = new ArrayList<Route>();
        if (left.containsKey(a)) search(a, b, new ArrayList<>(List.of(a)), 0, 0, left, left.get(a) * detour, found);
        found.sort(Comparator.comparingInt(Route::km));
        return found;
    }

    private static boolean serves(Route route, List<Load> loads) {
        return loads.stream().allMatch(l -> {
            int i = route.path().indexOf(l.from());
            return i >= 0 && route.path().indexOf(l.to()) > i;
        });
    }

    private void search(String u, String end, List<String> path, int km, double min,
                        Map<String, Integer> left, double max, List<Route> found) {
        if (u.equals(end)) {
            found.add(new Route(List.copyOf(path), km, min));
            return;
        }
        for (Road r : roads.getOrDefault(u, Map.of()).values()) {
            Integer rest = left.get(r.to());
            if (path.contains(r.to()) || rest == null || km + r.km() + rest > max) continue;
            path.add(r.to());
            double t = r.minutes() * (costs.rain() ? (r.ghat() ? 1.35 : 1.1) : 1);
            search(r.to(), end, path, km + r.km(), min + t, left, max, found);
            path.removeLast();
        }
    }

    private static final class Best { long value; List<Slot> set = List.of(); }

    /** Highest-paying set that fits on every segment. Looks at the 16 best-paying candidates. */
    private Leg match(Route route, List<Load> open, Set<Long> used, List<Load> carried, double capacity, String body) {
        var candidates = new ArrayList<Slot>();
        for (Load l : open) {
            int i = route.path().indexOf(l.from()), j = route.path().indexOf(l.to());
            if (!used.contains(l.id()) && l.tonnes() <= capacity && l.body().equals(body) && i >= 0 && j > i)
                candidates.add(new Slot(l, i, j));
        }
        candidates.sort(Comparator.comparingInt((Slot s) -> s.load().price()).reversed());
        var top = candidates.subList(0, Math.min(16, candidates.size()));
        long[] rest = new long[top.size() + 1];
        for (int n = top.size() - 1; n >= 0; n--) rest[n] = rest[n + 1] + top.get(n).load().price();
        // Loads already accepted stay on board whatever else is picked.
        var chosen = new ArrayList<Slot>();
        long[] weight = new long[route.path().size()];
        long value = 0;
        for (Load l : carried) {
            var slot = new Slot(l, route.path().indexOf(l.from()), route.path().indexOf(l.to()));
            for (int k = slot.i(); k < slot.j(); k++) weight[k] += Math.round(l.tonnes() * 1000);
            chosen.add(slot);
            value += l.price();
        }
        var best = new Best();
        best.value = value;
        best.set = List.copyOf(chosen);
        pick(0, value, chosen, top, rest, weight, Math.round(capacity * 1000), best);
        double tripCost = route.km() * (costs.km() + switch (body) {
            case "frozen" -> 10;
            case "chilled", "pharma" -> 8;
            default -> 0;
        }) + route.minutes() / 60 * costs.hour();
        return new Leg(route.path(), route.km(), route.minutes(),
                best.set.stream().map(Slot::load).toList(), best.value - tripCost);
    }

    private void pick(int n, long value, List<Slot> chosen, List<Slot> all, long[] rest,
                      long[] weight, long capacity, Best best) {
        if (value > best.value) {
            best.value = value;
            best.set = List.copyOf(chosen);
        }
        if (n >= all.size() || value + rest[n] <= best.value) return;
        Slot x = all.get(n);
        long kg = Math.round(x.load().tonnes() * 1000);
        boolean ok = chosen.stream().noneMatch(q -> q.i() < x.j() && x.i() < q.j() && clash(q.load(), x.load()));
        for (int k = x.i(); k < x.j(); k++) if (weight[k] + kg > capacity) ok = false;
        if (ok) {
            for (int k = x.i(); k < x.j(); k++) weight[k] += kg;
            chosen.add(x);
            pick(n + 1, value + x.load().price(), chosen, all, rest, weight, capacity, best);
            chosen.removeLast();
            for (int k = x.i(); k < x.j(); k++) weight[k] -= kg;
        }
        pick(n + 1, value, chosen, all, rest, weight, capacity, best);
    }

    /** Food never rides with contaminants. */
    private static boolean clash(Load a, Load b) {
        return ("F".equals(a.flag()) && "X".equals(b.flag())) || ("X".equals(a.flag()) && "F".equals(b.flag()));
    }

    private List<Leg> legs(String a, String b, List<Load> open, Set<Long> used, double capacity, String body) {
        return routes(a, b).stream().limit(12).map(r -> match(r, open, used, List.of(), capacity, body))
                .sorted(Comparator.comparingDouble(Leg::net).reversed()).limit(5).toList();
    }

    /** Round trips to one destination, most profitable first. */
    public List<Trip> trips(String home, String destination, List<Load> open, double capacity, String body) {
        var result = new ArrayList<Trip>();
        for (Leg out : legs(home, destination, open, Set.of(), capacity, body)) {
            var used = new HashSet<Long>();
            out.loads().forEach(l -> used.add(l.id()));
            for (Leg back : legs(destination, home, open, used, capacity, body)) {
                int nights = Math.max(0, (int) Math.ceil((out.minutes() + back.minutes()) / 600) - 1);
                result.add(new Trip(destination, out, back, nights, out.net() + back.net() - nights * costs.halt()));
            }
        }
        result.sort(Comparator.comparingDouble(Trip::profit).reversed());
        return result;
    }

    private static int nights(double minutes) {
        return Math.max(0, (int) Math.ceil(minutes / 600) - 1);
    }

    /** Driving time of the shortest route that serves these loads. */
    public double minutes(String from, String to, List<Load> loads) {
        return routes(from, to).stream().filter(r -> serves(r, loads)).findFirst().map(Route::minutes).orElse(0.0);
    }

    /**
     * Best way home from where the truck is, over any route up to twice the shortest.
     * Empty if no new load beats going back as things stand. The result may still be a loss,
     * which is worthwhile when the truck has to come home anyway.
     */
    public Optional<Homeward> homeward(String from, String home, List<Load> open, List<Load> carried,
                                       double outMinutes, double capacity, String body) {
        var carriedIds = new HashSet<Long>();
        carried.forEach(l -> carriedIds.add(l.id()));
        Leg best = null;
        double top = -Double.MAX_VALUE, baseline = -Double.MAX_VALUE;
        for (Route r : find(from, home, 2.0)) {
            if (!serves(r, carried)) continue;
            double halt = (nights(outMinutes + r.minutes()) - nights(outMinutes)) * costs.halt();
            baseline = Math.max(baseline, match(r, List.of(), carriedIds, carried, capacity, body).net() - halt);
            var leg = match(r, open, carriedIds, carried, capacity, body);
            if (leg.net() - halt > top) {
                top = leg.net() - halt;
                best = leg;
            }
        }
        if (best == null || best.loads().size() == carried.size() || top - baseline < 1) return Optional.empty();
        return Optional.of(new Homeward(best, top - baseline, top));
    }

    public Optional<Trip> best(String home, Collection<String> towns, List<Load> open, double capacity, String body) {
        return towns.stream().filter(t -> !t.equals(home))
                .flatMap(t -> trips(home, t, open, capacity, body).stream().limit(1))
                .filter(t -> !t.loads().isEmpty() && t.profit() > 0)
                .max(Comparator.comparingDouble(Trip::profit));
    }
}

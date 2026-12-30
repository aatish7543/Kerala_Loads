package com.example.loads;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class LoadService {
    public record Cargo(int id, String name, String bodyType, String temperature, double rateFactor, String foodFlag) {}
    public record Band(String id, double maxTonnes, double ratePerTkm, int minimum) {}
    public record Truck(long id, long driverId, String bodyType, double capacityT, String homeTownId) {}

    private static final String OPEN = """
            SELECT l.id, l.from_town_id AS "from", l.to_town_id AS "to", l.tonnes, l.price,
                   c.body_type AS body, c.food_flag AS flag
            FROM loads l JOIN cargo_types c ON c.id = l.cargo_type_id WHERE l.status = 'OPEN' ORDER BY l.id""";
    private static final String TRUCKS = """
            SELECT t.id, t.driver_id, t.body_type, t.capacity_t, u.home_town_id
            FROM trucks t JOIN users u ON u.id = t.driver_id""";

    private final JdbcClient db;

    public LoadService(JdbcClient db) {
        this.db = db;
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private Planner planner() {
        var s = db.sql("SELECT key, value FROM settings").query().listOfRows().stream()
                .collect(Collectors.toMap(r -> (String) r.get("key"), r -> (String) r.get("value")));
        var roads = db.sql("SELECT from_town_id AS \"from\", to_town_id AS \"to\", km, minutes, ghat FROM road_segments ORDER BY 1, 2")
                .query(Planner.Road.class).list();
        return new Planner(roads, new Planner.Costs(Double.parseDouble(s.get("km")), Double.parseDouble(s.get("hr")),
                Double.parseDouble(s.get("halt")), Double.parseDouble(s.get("detour")), Boolean.parseBoolean(s.get("rain"))));
    }

    private List<Planner.Load> openLoads() {
        return db.sql(OPEN).query(Planner.Load.class).list();
    }

    private List<String> townIds() {
        return db.sql("SELECT id FROM towns ORDER BY id").query(String.class).list();
    }

    public Truck truck(long driverId) {
        return db.sql(TRUCKS + " WHERE t.driver_id = ?").param(driverId).query(Truck.class).optional()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "No truck for this driver"));
    }

    public boolean hasTruck(long driverId) {
        return db.sql("SELECT count(*) FROM trucks WHERE driver_id = ?").param(driverId).query(Integer.class).single() > 0;
    }

    @Transactional
    public void addTruck(long driverId, String homeTown, String bodyType, double capacity) {
        if (!townIds().contains(homeTown)) throw error(HttpStatus.BAD_REQUEST, "Unknown town");
        db.sql("UPDATE users SET home_town_id = ? WHERE id = ?").params(homeTown, driverId).update();
        db.sql("INSERT INTO trucks (driver_id, body_type, capacity_t) VALUES (?,?,?)")
                .params(driverId, bodyType, capacity).update();
    }

    // ---- customer ----

    public Map<String, Object> quote(String from, String to, int cargoId, double tonnes) {
        var towns = townIds();
        if (from.equals(to) || !towns.contains(from) || !towns.contains(to))
            throw error(HttpStatus.BAD_REQUEST, "Choose two different, known towns");
        if (!(tonnes >= 0.5 && tonnes <= 10)) throw error(HttpStatus.BAD_REQUEST, "Weight must be 0.5 to 10 tonnes");
        var cargo = db.sql("SELECT * FROM cargo_types WHERE id = ?").param(cargoId).query(Cargo.class).optional()
                .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "Unknown goods type"));
        var band = db.sql("SELECT * FROM rate_bands WHERE max_tonnes >= ? ORDER BY max_tonnes LIMIT 1")
                .param(tonnes).query(Band.class).single();
        int km = planner().km(from, to);
        return Map.of("km", km, "bodyType", cargo.bodyType(), "temperature", cargo.temperature(),
                "price", Planner.price(tonnes, km, band.ratePerTkm(), cargo.rateFactor(), band.minimum()));
    }

    @Transactional
    public long post(long customer, String from, String to, int cargoId, double tonnes, Integer price) {
        var quote = quote(from, to, cargoId, tonnes);
        return db.sql("INSERT INTO loads (customer_id, from_town_id, to_town_id, cargo_type_id, tonnes, price) VALUES (?,?,?,?,?,?) RETURNING id")
                .params(customer, from, to, cargoId, tonnes, price != null ? price : quote.get("price"))
                .query(Long.class).single();
    }

    public List<Map<String, Object>> customerLoads(long customer) {
        return db.sql("""
                SELECT l.*, d.name AS driver_name,
                  (SELECT count(DISTINCT o.customer_id) FROM trip_loads x JOIN loads o ON o.id = x.load_id
                   WHERE x.trip_id = t.id AND o.customer_id <> l.customer_id) AS shared_with
                FROM loads l
                LEFT JOIN trip_loads tl ON tl.load_id = l.id AND tl.released_at IS NULL
                LEFT JOIN trips t ON t.id = tl.trip_id
                LEFT JOIN users d ON d.id = t.driver_id
                WHERE l.customer_id = ? ORDER BY l.id DESC""").param(customer).query().listOfRows();
    }

    public void reprice(long customer, long id, int price) {
        requireOpen(db.sql("UPDATE loads SET price = ? WHERE id = ? AND customer_id = ? AND status = 'OPEN'")
                .params(price, id, customer).update());
    }

    public void cancel(long customer, long id) {
        requireOpen(db.sql("UPDATE loads SET status = 'CANCELLED' WHERE id = ? AND customer_id = ? AND status = 'OPEN'")
                .params(id, customer).update());
    }

    private void requireOpen(int rows) {
        if (rows == 0) throw error(HttpStatus.CONFLICT, "Load not found or no longer open");
    }

    // ---- driver ----

    public Optional<Planner.Trip> suggest(long driver, String destination) {
        var t = truck(driver);
        var towns = destination == null ? townIds() : List.of(destination);
        return planner().best(t.homeTownId(), towns, openLoads(), t.capacityT(), t.bodyType());
    }

    /** The client names the loads it saw; the server rebuilds the trip and never trusts client figures. */
    @Transactional
    public long accept(long driver, String destination, Set<Long> out, Set<Long> back) {
        var t = truck(driver);
        if (destination.equals(t.homeTownId()) || !townIds().contains(destination))
            throw error(HttpStatus.BAD_REQUEST, "Invalid destination");
        var trip = planner().trips(t.homeTownId(), destination, openLoads(), t.capacityT(), t.bodyType()).stream()
                .filter(p -> !p.loads().isEmpty() && p.profit() > 0 && ids(p.out()).equals(out) && ids(p.back()).equals(back))
                .findFirst()
                .orElseThrow(() -> error(HttpStatus.CONFLICT, "Suggestion is out of date, fetch it again"));
        return save(t, trip);
    }

    private static Set<Long> ids(Planner.Leg leg) {
        return leg.loads().stream().map(Planner.Load::id).collect(Collectors.toSet());
    }

    /** Must run inside a transaction: all loads are taken or none. */
    private long save(Truck t, Planner.Trip trip) {
        long id = db.sql("INSERT INTO trips (driver_id, truck_id, destination_town_id, est_profit) VALUES (?,?,?,?) RETURNING id")
                .params(t.driverId(), t.id(), trip.destination(), Math.round(trip.profit())).query(Long.class).single();
        var all = trip.loads().stream().map(Planner.Load::id).toList();
        int taken = db.sql("UPDATE loads SET status = 'ASSIGNED' WHERE id IN (:ids) AND status = 'OPEN'")
                .param("ids", all).update();
        if (taken != all.size()) throw error(HttpStatus.CONFLICT, "A load was just taken, fetch a new suggestion");
        for (var leg : Map.of("OUT", trip.out(), "BACK", trip.back()).entrySet())
            for (var load : leg.getValue().loads())
                db.sql("INSERT INTO trip_loads (trip_id, load_id, leg) VALUES (?,?,?)")
                        .params(id, load.id(), leg.getKey()).update();
        return id;
    }

    public List<Map<String, Object>> trips(Long driver) {
        var sql = "SELECT t.*, u.name AS driver_name FROM trips t JOIN users u ON u.id = t.driver_id";
        var rows = driver == null ? db.sql(sql + " ORDER BY t.id DESC").query().listOfRows()
                : db.sql(sql + " WHERE t.driver_id = ? ORDER BY t.id DESC").param(driver).query().listOfRows();
        for (var row : rows)
            row.put("loads", db.sql("""
                    SELECT x.leg, l.id, l.from_town_id, l.to_town_id, l.tonnes, l.price, l.status,
                           c.name AS cargo, u.name AS customer
                    FROM trip_loads x JOIN loads l ON l.id = x.load_id JOIN users u ON u.id = l.customer_id
                    JOIN cargo_types c ON c.id = l.cargo_type_id WHERE x.trip_id = ?""")
                    .param(row.get("id")).query().listOfRows());
        return rows;
    }

    /** The caller names the leg, so a repeated tap cannot confirm the next one. */
    @Transactional
    public void deliver(long driver, long tripId, String leg) {
        String now = leg.equals("OUT") ? "GOING" : "RETURNING";
        String next = leg.equals("OUT") ? "RETURNING" : "COMPLETED";
        int rows = db.sql("UPDATE trips SET status = ? WHERE id = ? AND driver_id = ? AND status = ?")
                .params(next, tripId, driver, now).update();
        if (rows == 0) throw error(HttpStatus.CONFLICT, "Trip is not at this leg");
        db.sql("UPDATE loads SET status = 'DELIVERED' WHERE id IN (SELECT load_id FROM trip_loads WHERE trip_id = ? AND leg = ?)")
                .params(tripId, leg).update();
    }

    // ---- way home ----

    private record Active(long id, String destination) {}
    private record Plan(Truck truck, Active trip, String from, List<Planner.Load> carried, Optional<Planner.Homeward> result) {}

    private List<Planner.Load> tripLoads(long trip, String leg) {
        return db.sql("""
                SELECT l.id, l.from_town_id AS "from", l.to_town_id AS "to", l.tonnes, l.price,
                       c.body_type AS body, c.food_flag AS flag
                FROM trip_loads x JOIN loads l ON l.id = x.load_id JOIN cargo_types c ON c.id = l.cargo_type_id
                WHERE x.trip_id = ? AND x.leg = ? AND x.released_at IS NULL ORDER BY l.id""")
                .params(trip, leg).query(Planner.Load.class).list();
    }

    /** On a trip the truck comes back from its destination; otherwise the driver says where it is. */
    private Plan plan(long driver, String from, boolean lock) {
        var t = truck(driver);
        var trip = db.sql("SELECT id, destination_town_id AS destination FROM trips WHERE driver_id = ? AND status <> 'COMPLETED'"
                        + (lock ? " FOR UPDATE" : ""))
                .param(driver).query(Active.class).optional().orElse(null);
        if (trip != null) from = trip.destination();
        if (from == null || from.equals(t.homeTownId()) || !townIds().contains(from))
            throw error(HttpStatus.BAD_REQUEST, "Choose the town your truck is in, away from home");
        var planner = planner();
        List<Planner.Load> carried = trip == null ? List.of() : tripLoads(trip.id(), "BACK");
        var sent = trip == null ? List.<Planner.Load>of() : tripLoads(trip.id(), "OUT");
        // A return-only trip has no outbound loads and no outbound drive to count.
        double outMinutes = sent.isEmpty() ? 0 : planner.minutes(t.homeTownId(), from, sent);
        return new Plan(t, trip, from, carried, planner.homeward(from, t.homeTownId(), openLoads(), carried,
                outMinutes, t.capacityT(), t.bodyType()));
    }

    public Map<String, Object> homeward(long driver, String from) {
        var p = plan(driver, from, false);
        if (p.result().isEmpty()) return Map.of("found", false);
        var r = p.result().get();
        var out = new HashMap<String, Object>();
        out.put("found", true);
        out.put("from", p.from());
        out.put("tripId", p.trip() == null ? null : p.trip().id());
        out.put("leg", r.back());
        out.put("newLoadIds", r.back().loads().stream().map(Planner.Load::id).filter(i -> !p.carried().stream().map(Planner.Load::id).toList().contains(i)).toList());
        out.put("extra", r.extra());
        out.put("profit", r.profit());
        return out;
    }

    /** Adds return loads to the current trip, or starts a return-only trip. */
    @Transactional
    public long takeHomeward(long driver, String from, Long tripId, Set<Long> loadIds) {
        var p = plan(driver, from, true);
        Long current = p.trip() == null ? null : p.trip().id();
        if (!Objects.equals(current, tripId) || p.result().isEmpty() || !ids(p.result().get().back()).equals(loadIds))
            throw error(HttpStatus.CONFLICT, "Suggestion is out of date, fetch it again");
        var r = p.result().get();
        var had = p.carried().stream().map(Planner.Load::id).collect(Collectors.toSet());
        var added = loadIds.stream().filter(i -> !had.contains(i)).toList();
        long id;
        if (p.trip() == null) {
            id = db.sql("INSERT INTO trips (driver_id, truck_id, destination_town_id, est_profit, status) VALUES (?,?,?,?,'RETURNING') RETURNING id")
                    .params(driver, p.truck().id(), p.from(), Math.round(r.profit())).query(Long.class).single();
        } else {
            id = p.trip().id();
            db.sql("UPDATE trips SET est_profit = est_profit + ? WHERE id = ?").params(Math.round(r.extra()), id).update();
        }
        int taken = db.sql("UPDATE loads SET status = 'ASSIGNED' WHERE id IN (:ids) AND status = 'OPEN'")
                .param("ids", added).update();
        if (taken != added.size()) throw error(HttpStatus.CONFLICT, "A load was just taken, fetch a new suggestion");
        for (long load : added)
            db.sql("INSERT INTO trip_loads (trip_id, load_id, leg) VALUES (?,?,'BACK')").params(id, load).update();
        return id;
    }

    // ---- dispatcher ----

    /** Repeatedly gives the most profitable trip to a free truck. Greedy, so not always optimal. */
    @Transactional
    public int clubAll() {
        var free = new ArrayList<>(db.sql(TRUCKS + " WHERE t.driver_id NOT IN (SELECT driver_id FROM trips WHERE status <> 'COMPLETED') ORDER BY t.id")
                .query(Truck.class).list());
        var planner = planner();
        var towns = townIds();
        int made = 0;
        while (!free.isEmpty()) {
            var open = openLoads();
            Truck chosen = null;
            Planner.Trip top = null;
            for (Truck t : free) {
                var p = planner.best(t.homeTownId(), towns, open, t.capacityT(), t.bodyType()).orElse(null);
                if (p != null && p.profit() > 0 && (top == null || p.profit() > top.profit())) {
                    top = p;
                    chosen = t;
                }
            }
            if (top == null) break;
            save(chosen, top);
            free.remove(chosen);
            made++;
        }
        return made;
    }

    public List<Map<String, Object>> allLoads() {
        return db.sql("SELECT * FROM loads ORDER BY id DESC").query().listOfRows();
    }

    public void setRate(String band, double rate, int minimum) {
        if (db.sql("UPDATE rate_bands SET rate_per_tkm = ?, minimum = ? WHERE id = ?").params(rate, minimum, band).update() == 0)
            throw error(HttpStatus.NOT_FOUND, "Unknown rate band");
    }
}

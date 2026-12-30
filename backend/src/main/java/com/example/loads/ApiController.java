package com.example.loads;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
public class ApiController {
    public record NewLoad(@NotBlank String from, @NotBlank String to, @NotNull Integer cargoTypeId,
                          @NotNull @DecimalMin("0.5") @DecimalMax("10") @Digits(integer = 2, fraction = 2) Double tonnes,
                          @Min(1) @Max(10_000_000) Integer price) {}
    public record Price(@NotNull @Min(1) @Max(10_000_000) Integer price) {}
    public record Accept(@NotBlank String destination, @NotNull Set<Long> outLoadIds, @NotNull Set<Long> backLoadIds) {}
    public record TakeHomeward(String from, Long tripId, @NotEmpty Set<Long> loadIds) {}
    public record Delivery(@NotNull @Pattern(regexp = "OUT|BACK") String leg) {}
    public record Rate(@NotNull @PositiveOrZero Double ratePerTkm, @NotNull @PositiveOrZero Integer minimum) {}

    public record NewTruck(@NotBlank String homeTown,
                           @NotNull @Pattern(regexp = "dry|frozen|chilled|pharma|hazard") String bodyType,
                           @NotNull @DecimalMin("0.5") @DecimalMax("40") Double capacityTonnes) {}

    private final LoadService service;
    private final JdbcClient db;

    public ApiController(LoadService service, JdbcClient db) {
        this.service = service;
        this.db = db;
    }

    private static long id(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        var username = db.sql("SELECT username FROM users WHERE id = ?").param(id(jwt)).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
        return Map.of("username", username, "roles", jwt.getClaimAsStringList("roles"));
    }

    @GetMapping("/towns")
    public List<Map<String, Object>> towns() {
        return db.sql("SELECT * FROM towns ORDER BY name").query().listOfRows();
    }

    @GetMapping("/cargo-types")
    public List<Map<String, Object>> cargoTypes() {
        return db.sql("SELECT * FROM cargo_types ORDER BY id").query().listOfRows();
    }

    @GetMapping("/quote")
    public Map<String, Object> quote(@RequestParam String from, @RequestParam String to,
                                     @RequestParam int cargoTypeId, @RequestParam double tonnes) {
        return service.quote(from, to, cargoTypeId, tonnes);
    }

    @PostMapping("/customer/loads")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> post(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NewLoad r) {
        return Map.of("id", service.post(id(jwt), r.from(), r.to(), r.cargoTypeId(), r.tonnes(), r.price()));
    }

    @GetMapping("/customer/loads")
    public List<Map<String, Object>> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.customerLoads(id(jwt));
    }

    @PatchMapping("/customer/loads/{loadId}")
    public void reprice(@AuthenticationPrincipal Jwt jwt, @PathVariable long loadId, @Valid @RequestBody Price r) {
        service.reprice(id(jwt), loadId, r.price());
    }

    @DeleteMapping("/customer/loads/{loadId}")
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable long loadId) {
        service.cancel(id(jwt), loadId);
    }

    /** Lets drivers who registered before trucks existed add one. */
    @GetMapping("/driver/truck")
    public Map<String, Boolean> truck(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("found", service.hasTruck(id(jwt)));
    }

    @PostMapping("/driver/truck")
    @ResponseStatus(HttpStatus.CREATED)
    public void addTruck(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NewTruck r) {
        service.addTruck(id(jwt), r.homeTown(), r.bodyType(), r.capacityTonnes());
    }

    @GetMapping("/driver/suggestion")
    public Map<String, Object> suggest(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String destination) {
        return service.suggest(id(jwt), destination)
                .map(t -> Map.<String, Object>of("found", true, "trip", t))
                .orElse(Map.of("found", false));
    }

    @PostMapping("/driver/trips")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> accept(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Accept r) {
        return Map.of("tripId", service.accept(id(jwt), r.destination(), r.outLoadIds(), r.backLoadIds()));
    }

    @GetMapping("/driver/trips")
    public List<Map<String, Object>> myTrips(@AuthenticationPrincipal Jwt jwt) {
        return service.trips(id(jwt));
    }

    /** Loads for the way home. from is only needed when the driver has no active trip. */
    @GetMapping("/driver/homeward")
    public Map<String, Object> homeward(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String from) {
        return service.homeward(id(jwt), from);
    }

    @PostMapping("/driver/homeward")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> takeHomeward(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TakeHomeward r) {
        return Map.of("tripId", service.takeHomeward(id(jwt), r.from(), r.tripId(), r.loadIds()));
    }

    @PostMapping("/driver/trips/{tripId}/deliver")
    public void deliver(@AuthenticationPrincipal Jwt jwt, @PathVariable long tripId, @Valid @RequestBody Delivery r) {
        service.deliver(id(jwt), tripId, r.leg());
    }

    @GetMapping("/dispatcher/loads")
    public List<Map<String, Object>> loads() {
        return service.allLoads();
    }

    @GetMapping("/dispatcher/trips")
    public List<Map<String, Object>> trips() {
        return service.trips(null);
    }

    @PostMapping("/dispatcher/club")
    public Map<String, Integer> club() {
        return Map.of("tripsCreated", service.clubAll());
    }

    @GetMapping("/dispatcher/rates")
    public List<Map<String, Object>> rates() {
        return db.sql("SELECT id, rate_per_tkm, minimum FROM rate_bands ORDER BY max_tonnes").query().listOfRows();
    }

    @PutMapping("/dispatcher/rates/{band}")
    public void rate(@PathVariable String band, @Valid @RequestBody Rate r) {
        service.setRate(band, r.ratePerTkm(), r.minimum());
    }
}

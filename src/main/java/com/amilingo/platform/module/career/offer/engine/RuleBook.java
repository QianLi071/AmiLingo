package com.amilingo.platform.module.career.offer.engine;

import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Immutable set of versioned rules the engine may use. Rules are data (rules.json / database), never code constants.
 * A comparison records the exact codes it used, so it can be recomputed later with the same versions.
 */
public record RuleBook(List<RuleVersion> versions) {

    public record RuleVersion(String code, String region, String kind, String city, LocalDate effectiveFrom,
                              LocalDate effectiveTo, JsonNode params, List<String> toVerify) {

        boolean covers(LocalDate date) {
            return !effectiveFrom.isAfter(date) && (effectiveTo == null || !effectiveTo.isBefore(date));
        }

        public double num(String field) {
            JsonNode node = params.path(field);
            if (!node.isNumber()) {
                throw new IllegalStateException("Rule " + code + " is missing numeric field " + field);
            }
            return node.asDouble();
        }

        public double numOr(String field, double fallback) {
            JsonNode node = params.path(field);
            return node.isNumber() ? node.asDouble() : fallback;
        }
    }

    /** Latest version of a region/kind (and city, when given) that is in force on the date. */
    public Optional<RuleVersion> find(String region, String kind, String city, LocalDate date) {
        return versions.stream()
                .filter(v -> v.region().equals(region) && v.kind().equals(kind))
                .filter(v -> city == null || city.equals(v.city()))
                .filter(v -> v.covers(date))
                .max(Comparator.comparing(RuleVersion::effectiveFrom));
    }

    public Optional<RuleVersion> byCode(String code) {
        return versions.stream().filter(v -> v.code().equals(code)).findFirst();
    }

    /** Reads the "versions" array of rules.json (or the same shape from the database). */
    public static RuleBook fromJson(JsonNode root) {
        List<RuleVersion> list = new java.util.ArrayList<>();
        for (JsonNode v : root.path("versions")) {
            list.add(fromNode(v));
        }
        return new RuleBook(List.copyOf(list));
    }

    public static RuleVersion fromNode(JsonNode v) {
        List<String> verify = new java.util.ArrayList<>();
        v.path("toVerify").forEach(n -> verify.add(n.asString()));
        JsonNode to = v.path("effectiveTo");
        return new RuleVersion(v.path("code").asString(), v.path("region").asString(), v.path("kind").asString(),
                v.path("city").isMissingNode() || v.path("city").isNull() ? null : v.path("city").asString(),
                LocalDate.parse(v.path("effectiveFrom").asString()),
                to.isMissingNode() || to.isNull() ? null : LocalDate.parse(to.asString()),
                v.path("params"), List.copyOf(verify));
    }

    /** Restrict to the given codes: used to recompute a saved comparison with its original rule versions. */
    public RuleBook only(List<String> codes) {
        return new RuleBook(versions.stream().filter(v -> codes.contains(v.code())).toList());
    }
}

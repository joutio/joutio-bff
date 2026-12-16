package com.joutio.bff.telemetry.domain.model;

import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Set;

/**
 * Garde-fous de la télémétrie : allowlist d'événements, valeurs d'étiquettes bornées, limites de débit par joueur,
 * troncature des diagnostics. Aucune propriété libre n'atteint un label.
 */
public final class TelemetryRules {

    public static final Set<String> EVENTS = Set.of(
            "onboarding_started",
            "onboarding_completed",
            "onboarding_skipped",
            "play_mode_opened",
            "duel_start_requested",
            "matchmaking_expired",
            "result_viewed",
            "paywall_viewed");
    public static final int EVENTS_PER_MINUTE = 120;
    public static final int ERRORS_PER_MINUTE = 20;
    public static final int MAX_MESSAGE_LENGTH = 500;
    public static final int MAX_STACK_LENGTH = 4000;
    public static final int MAX_ROUTE_LENGTH = 120;
    public static final int MAX_BUILD_ID_LENGTH = 64;
    public static final int MAX_SOURCE_LENGTH = 120;

    private static final Set<String> MODES = Set.of("public", "bot", "challenge", "private");
    private static final Set<String> OUTCOMES = Set.of("win", "loss", "draw");
    private static final Set<String> CLIENT_ERROR_TYPES = Set.of(
            "JS_ERROR", "UNHANDLED_REJECTION", "REACT_RENDER", "API_ERROR");
    private static final String UNKNOWN = "unknown";

    private TelemetryRules() {
    }

    static String mode(@Nullable String value) {
        return bounded(value, MODES);
    }

    static String outcome(@Nullable String value) {
        return bounded(value, OUTCOMES);
    }

    /** {@code "true"}, {@code "false"} ou {@code ""}. */
    static String flag(@Nullable String value) {
        if (value == null) {
            return "";
        }
        String flag = value.toLowerCase(Locale.ROOT);
        if (flag.equals("true") || flag.equals("false")) {
            return flag;
        }
        return "";
    }

    static String errorType(String type) {
        if (CLIENT_ERROR_TYPES.contains(type)) {
            return type;
        }
        return "UNKNOWN";
    }

    /** Remplace les identifiants variables d'une route par {@code {id}} pour borner la cardinalité. */
    public static String normalizeRoute(@Nullable String route) {
        if (route == null || route.isBlank()) {
            return "";
        }
        String normalized = route
                .replaceAll("(?i)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "/{id}")
                .replaceAll("/\\d+", "/{id}");
        return truncate(normalized, MAX_ROUTE_LENGTH);
    }

    /** Le texte sur une seule ligne, coupé à {@code max} caractères ; {@code ""} s'il manque. */
    public static String truncate(@Nullable String value, int max) {
        if (value == null) {
            return "";
        }
        String singleLine = value.replace('\n', ' ').replace('\r', ' ');
        if (singleLine.length() <= max) {
            return singleLine;
        }
        return singleLine.substring(0, max);
    }

    private static String bounded(@Nullable String value, Set<String> allowed) {
        if (value == null) {
            return "";
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        if (allowed.contains(normalized)) {
            return normalized;
        }
        return UNKNOWN;
    }
}

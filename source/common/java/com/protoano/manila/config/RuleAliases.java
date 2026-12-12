package com.protoano.manila.config;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RuleAliases {
    private static final Map<String, List<String>> ALIASES = Map.ofEntries(
        Map.entry("fire_spread", List.of("fire_spread", "doFireTick", "fire_spread_radius_around_player")),
        Map.entry("require_recipes", List.of("require_recipes", "doLimitedCrafting", "limited_crafting")),
        Map.entry("elytra_movement_check", List.of("elytra_movement_check", "disableElytraMovementCheck")),
        Map.entry("player_movement_check", List.of("player_movement_check", "disablePlayerMovementCheck")),
        Map.entry("raids", List.of("raids", "disableRaids")),
        Map.entry("show_advancement_messages", List.of("show_advancement_messages", "announceAdvancements")),
        Map.entry("advance_time", List.of("advance_time", "doDaylightCycle")),
        Map.entry("advance_weather", List.of("advance_weather", "doWeatherCycle")),
        Map.entry("block_drops", List.of("block_drops", "doTileDrops")),
        Map.entry("entity_drops", List.of("entity_drops", "doEntityDrops")),
        Map.entry("mob_drops", List.of("mob_drops", "doMobLoot")),
        Map.entry("spawn_mobs", List.of("spawn_mobs", "doMobSpawning")),
        Map.entry("spawn_patrols", List.of("spawn_patrols", "doPatrolSpawning")),
        Map.entry("spawn_phantoms", List.of("spawn_phantoms", "doInsomnia")),
        Map.entry("spawn_wandering_traders", List.of("spawn_wandering_traders", "doTraderSpawning")),
        Map.entry("spawn_wardens", List.of("spawn_wardens", "doWardenSpawning")),
        Map.entry("spread_vines", List.of("spread_vines", "doVinesSpread")),
        Map.entry("immediate_respawn", List.of("immediate_respawn", "doImmediateRespawn")),
        Map.entry("natural_health_regeneration", List.of("natural_health_regeneration", "naturalRegeneration")),
        Map.entry("respawn_radius", List.of("respawn_radius", "spawnRadius")),
        Map.entry("max_block_modifications", List.of("max_block_modifications", "commandModificationBlockLimit")),
        Map.entry("max_command_forks", List.of("max_command_forks", "maxCommandForkCount")),
        Map.entry("max_command_sequence_length", List.of("max_command_sequence_length", "maxCommandChainLength")),
        Map.entry("max_minecart_speed", List.of("max_minecart_speed", "minecartMaxSpeed")),
        Map.entry("max_snow_accumulation_height", List.of("max_snow_accumulation_height", "snowAccumulationHeight"))
    );

    private RuleAliases() {
    }

    public static String normalize(String key) {
        String name = key;
        if (name.startsWith("gamerules.")) {
            name = name.substring("gamerules.".length());
        }
        if (name.startsWith("minecraft:")) {
            name = name.substring("minecraft:".length());
        }
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }

    public static boolean matches(String requested, String actual) {
        String key = normalize(requested);
        if (key.equals(normalize(actual))) {
            return true;
        }
        for (List<String> group : ALIASES.values()) {
            boolean requestedFound = group.stream().anyMatch(alias -> normalize(alias).equals(key));
            boolean actualFound = group.stream().anyMatch(alias -> normalize(alias).equals(normalize(actual)));
            if (requestedFound && actualFound) {
                return true;
            }
        }
        return false;
    }

    public static List<String> group(String requested) {
        if (normalize(requested).equals("explosion_drop_decay")) {
            return List.of("mob_explosion_drop_decay", "tnt_explosion_drop_decay", "block_explosion_drop_decay");
        }
        return List.of(requested);
    }

    public static boolean inverted(String requested, String actual) {
        String name = normalize(requested);
        String runtime = normalize(actual);
        boolean inverseRule = name.contains("movement_check") || name.equals("raids") || name.equals("disable_raids");
        return inverseRule && matches(requested, actual)
            && (name.startsWith("disable_") != runtime.startsWith("disable_"));
    }
}

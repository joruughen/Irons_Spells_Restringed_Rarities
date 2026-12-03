package com.jorughen.ironsrestrictedrarities.config;

import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RarityConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.EnumValue<RarityBasis> RARITY_BASIS;
    public static final ForgeConfigSpec.BooleanValue RESTRICT_COMMAND_CASTS;
    public static final ForgeConfigSpec.BooleanValue SHOW_DENIED_MESSAGE;
    public static final ForgeConfigSpec.BooleanValue NOTIFY_ON_CHANGE;

    /** Toggle global por rareza: si está activo, TODOS los jugadores tienen esa rareza desbloqueada. */
    public static final Map<SpellRarity, ForgeConfigSpec.BooleanValue> GLOBAL_UNLOCKS = new EnumMap<>(SpellRarity.class);
    /** Lista por rareza de jugadores (nombre o UUID) con desbloqueo individual escrito en la config. */
    public static final Map<SpellRarity, ForgeConfigSpec.ConfigValue<List<? extends String>>> INDIVIDUAL_UNLOCKS = new EnumMap<>(SpellRarity.class);

    public enum RarityBasis {
        /** Rareza correspondiente al nivel con el que se lanza el hechizo (incluye bonus de nivel). Es lo que muestran pergaminos y libros. */
        CAST_LEVEL,
        /** Rareza mínima intrínseca del hechizo, sin importar el nivel. */
        SPELL_MIN_RARITY
    }

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Opciones generales").push("general");
        ENABLED = b.comment("Activa o desactiva por completo la restricción de rarezas.")
                .define("enabled", true);
        RARITY_BASIS = b.comment(
                        "Cómo se determina la rareza de un hechizo al lanzarlo:",
                        "  CAST_LEVEL       -> rareza según el nivel con el que se lanza (la que se ve en pergaminos/libros).",
                        "  SPELL_MIN_RARITY -> rareza mínima del hechizo, sin importar su nivel.")
                .defineEnum("rarityBasis", RarityBasis.CAST_LEVEL);
        RESTRICT_COMMAND_CASTS = b.comment("Si es true, el comando /cast de Iron's Spellbooks también respeta la restricción.")
                .define("restrictCommandCasts", false);
        SHOW_DENIED_MESSAGE = b.comment("Muestra un mensaje en la barra de acción cuando se bloquea un hechizo.")
                .define("showDeniedMessage", true);
        NOTIFY_ON_CHANGE = b.comment("Avisa al jugador cuando /spellrarity cambia su desbloqueo personal.")
                .define("notifyPlayerOnChange", true);
        b.pop();

        b.comment(
                "Desbloqueo GLOBAL por rareza (todos los jugadores).",
                "Al desactivarlo, los jugadores vuelven a depender de su desbloqueo individual.",
                "Desbloquear una rareza incluye todas las inferiores.").push("global_unlocks");
        for (SpellRarity r : SpellRarity.values()) {
            GLOBAL_UNLOCKS.put(r, b.define(key(r), false));
        }
        b.pop();

        b.comment(
                "Desbloqueos INDIVIDUALES escritos en la config, por rareza.",
                "Lista de nombres de jugador o UUIDs, p. ej. [\"Steve\", \"069a79f4-44e9-4726-a5be-fca90e38aaf5\"].",
                "Se suman a los desbloqueos otorgados con /spellrarity (que se guardan en los datos del jugador).",
                "Desbloquear una rareza incluye todas las inferiores.").push("individual_unlocks");
        for (SpellRarity r : SpellRarity.values()) {
            INDIVIDUAL_UNLOCKS.put(r, b.defineListAllowEmpty(List.of(key(r)), ArrayList::new, o -> o instanceof String));
        }
        b.pop();

        SPEC = b.build();
    }

    private static String key(SpellRarity r) {
        return r.name().toLowerCase(Locale.ROOT);
    }

    private RarityConfig() {}
}

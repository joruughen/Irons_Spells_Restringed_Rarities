package com.jorughen.ironsrestrictedrarities;

import com.jorughen.ironsrestrictedrarities.config.RarityConfig;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Lógica central de desbloqueos. Cada fuente se expresa como la rareza MÁS ALTA desbloqueada
 * (o null si ninguna); como desbloquear una rareza incluye las inferiores, basta con comparar ordinales.
 */
public final class RarityAccess {
    private static final String NBT_ROOT = IronsRestrictedRarities.MOD_ID;
    private static final String NBT_PERSONAL = "personal_max_rarity";

    private RarityAccess() {}

    public static boolean canCast(Player player, SpellRarity rarity) {
        if (!RarityConfig.ENABLED.get()) return true;
        SpellRarity max = effectiveMax(player);
        return max != null && max.compareTo(rarity) >= 0;
    }

    @Nullable
    public static SpellRarity effectiveMax(Player player) {
        return higher(higher(getPersonal(player), getFromConfigList(player)), getGlobal());
    }

    /** Desbloqueo individual guardado en los datos persistentes del jugador (sobrevive a muertes). */
    @Nullable
    public static SpellRarity getPersonal(Player player) {
        CompoundTag tag = modTag(player);
        if (!tag.contains(NBT_PERSONAL)) return null;
        return fromOrdinal(tag.getInt(NBT_PERSONAL));
    }

    public static void setPersonal(Player player, @Nullable SpellRarity rarity) {
        CompoundTag tag = modTag(player);
        if (rarity == null) tag.remove(NBT_PERSONAL);
        else tag.putInt(NBT_PERSONAL, rarity.ordinal());
    }

    /** Desbloqueo individual escrito en la config del servidor. */
    @Nullable
    public static SpellRarity getFromConfigList(Player player) {
        String name = player.getGameProfile().getName();
        String uuid = player.getUUID().toString();
        SpellRarity best = null;
        for (SpellRarity r : SpellRarity.values()) {
            List<? extends String> entries = RarityConfig.INDIVIDUAL_UNLOCKS.get(r).get();
            for (String e : entries) {
                String s = e.trim();
                if (s.equalsIgnoreCase(name) || s.equalsIgnoreCase(uuid)) {
                    best = higher(best, r);
                    break;
                }
            }
        }
        return best;
    }

    /** Rareza más alta con el toggle global activado. */
    @Nullable
    public static SpellRarity getGlobal() {
        SpellRarity best = null;
        for (SpellRarity r : SpellRarity.values()) {
            if (RarityConfig.GLOBAL_UNLOCKS.get(r).get()) best = higher(best, r);
        }
        return best;
    }

    @Nullable
    public static SpellRarity higher(@Nullable SpellRarity a, @Nullable SpellRarity b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.compareTo(b) >= 0 ? a : b;
    }

    @Nullable
    public static SpellRarity fromOrdinal(int ordinal) {
        SpellRarity[] values = SpellRarity.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }

    @Nullable
    public static SpellRarity parse(String s) {
        try {
            return SpellRarity.valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static CompoundTag modTag(Player player) {
        CompoundTag persistent = player.getPersistentData();
        // PERSISTED_NBT_TAG es copiado por Forge al reaparecer tras morir.
        CompoundTag persisted = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persistent.contains(Player.PERSISTED_NBT_TAG)) persistent.put(Player.PERSISTED_NBT_TAG, persisted);
        CompoundTag mod = persisted.getCompound(NBT_ROOT);
        if (!persisted.contains(NBT_ROOT)) persisted.put(NBT_ROOT, mod);
        return mod;
    }
}

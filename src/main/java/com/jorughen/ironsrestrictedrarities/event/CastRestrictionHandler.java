package com.jorughen.ironsrestrictedrarities.event;

import com.jorughen.ironsrestrictedrarities.RarityAccess;
import com.jorughen.ironsrestrictedrarities.config.RarityConfig;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class CastRestrictionHandler {

    /**
     * Iron's Spellbooks lanza este evento en el servidor justo antes de iniciar cualquier hechizo
     * de un jugador (libro, pergamino, arma con hechizo, /cast). Cancelarlo impide el lanzamiento
     * sin consumir maná, cooldown ni el pergamino.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onSpellPreCast(SpellPreCastEvent event) {
        if (!RarityConfig.ENABLED.get()) return;
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        if (event.getCastSource() == CastSource.COMMAND && !RarityConfig.RESTRICT_COMMAND_CASTS.get()) return;

        AbstractSpell spell = SpellRegistry.getSpell(event.getSpellId());
        if (spell == null || spell == SpellRegistry.none()) return;

        SpellRarity rarity = rarityOf(spell, event.getSpellLevel());
        if (RarityAccess.canCast(player, rarity)) return;

        event.setCanceled(true);
        if (RarityConfig.SHOW_DENIED_MESSAGE.get()) {
            player.displayClientMessage(Component.translatableWithFallback(
                    "message.irons_restricted_rarities.denied",
                    "You have not unlocked %s spells yet",
                    rarity.getDisplayName().withStyle(rarity.getChatFormatting())), true);
        }
    }

    private static SpellRarity rarityOf(AbstractSpell spell, int level) {
        if (RarityConfig.RARITY_BASIS.get() == RarityConfig.RarityBasis.SPELL_MIN_RARITY) {
            SpellRarity min = RarityAccess.fromOrdinal(spell.getMinRarity());
            if (min != null) return min;
        }
        return spell.getRarity(level);
    }
}

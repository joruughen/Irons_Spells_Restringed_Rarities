package com.jorughen.ironsrestrictedrarities;

import com.jorughen.ironsrestrictedrarities.command.SpellRarityCommand;
import com.jorughen.ironsrestrictedrarities.config.RarityConfig;
import com.jorughen.ironsrestrictedrarities.event.CastRestrictionHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(IronsRestrictedRarities.MOD_ID)
public final class IronsRestrictedRarities {
    public static final String MOD_ID = "irons_restricted_rarities";

    public IronsRestrictedRarities() {
        // Config de tipo SERVER: vive en <mundo>/serverconfig/irons_restricted_rarities-server.toml
        // y Forge la recarga en caliente al guardar el archivo.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, RarityConfig.SPEC);

        MinecraftForge.EVENT_BUS.register(new CastRestrictionHandler());
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                SpellRarityCommand.register(event.getDispatcher()));
    }
}

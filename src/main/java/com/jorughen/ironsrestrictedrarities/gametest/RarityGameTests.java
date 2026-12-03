package com.jorughen.ironsrestrictedrarities.gametest;

import com.jorughen.ironsrestrictedrarities.IronsRestrictedRarities;
import com.jorughen.ironsrestrictedrarities.RarityAccess;
import com.jorughen.ironsrestrictedrarities.config.RarityConfig;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import com.electronwill.nightconfig.core.file.FileWatcher;
import com.mojang.authlib.GameProfile;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * GameTests de integración (solo en desarrollo, excluidos del jar).
 * Ejecutar con: ./gradlew runGameTestServer
 * Cada test va en su propio batch para que corran en serie, ya que modifican la config global.
 */
@GameTestHolder(IronsRestrictedRarities.MOD_ID)
@PrefixGameTestTemplate(false)
public class RarityGameTests {
    private static final String T = "empty";

    // ---------- utilidades ----------

    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static boolean configWatchRemoved;

    /**
     * Las pruebas cambian la config con set(), que guarda el .toml en disco. Forge vigila ese archivo y lo
     * recarga en otro hilo, lo que pisaría los valores puestos por la prueba siguiente (test inestable).
     * Durante los GameTests dejamos de vigilar SOLO nuestro archivo de config.
     */
    private static void stopConfigFileWatcher() {
        if (configWatchRemoved) return;
        for (ModConfig c : ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER)) {
            if (c.getModId().equals(IronsRestrictedRarities.MOD_ID)) {
                FileWatcher.defaultInstance().removeWatch(c.getFullPath());
            }
        }
        configWatchRemoved = true;
    }

    /**
     * Jugador simulado "conectado" mediante un EmbeddedChannel de Netty. El mock de vanilla deja el canal
     * en null y algunos mods (Forge networking, Curios, Iron's...) fallan al enviarle paquetes al entrar.
     */
    private static ServerPlayer player(GameTestHelper h) {
        stopConfigFileWatcher();
        resetConfig();
        MinecraftServer server = h.getLevel().getServer();
        Connection conn = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(conn); // activa el canal: Connection.channel() deja de ser null
        String name = "irr_mock_" + COUNTER.incrementAndGet();
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        server.getPlayerList().placeNewPlayer(conn, p);
        RarityAccess.setPersonal(p, null);
        return p;
    }

    private static void cleanup(GameTestHelper h, ServerPlayer p) {
        resetConfig();
        h.getLevel().getServer().getPlayerList().remove(p);
        p.connection.connection.channel().close();
    }

    private static void resetConfig() {
        RarityConfig.ENABLED.set(true);
        RarityConfig.RARITY_BASIS.set(RarityConfig.RarityBasis.CAST_LEVEL);
        RarityConfig.RESTRICT_COMMAND_CASTS.set(false);
        for (SpellRarity r : SpellRarity.values()) {
            RarityConfig.GLOBAL_UNLOCKS.get(r).set(false);
            RarityConfig.INDIVIDUAL_UNLOCKS.get(r).set(List.of());
        }
    }

    /** Busca un hechizo habilitado y un nivel cuya rareza sea exactamente la pedida. */
    private record SpellAt(AbstractSpell spell, int level) {}

    private static SpellAt spellOf(SpellRarity rarity) {
        for (AbstractSpell s : SpellRegistry.getEnabledSpells()) {
            for (int lvl = 1; lvl <= s.getMaxLevel(); lvl++) {
                if (s.getRarity(lvl) == rarity) return new SpellAt(s, lvl);
            }
        }
        throw new IllegalStateException("No hay hechizo de rareza " + rarity);
    }

    /** Dispara el mismo evento que Iron's antes de lanzar un hechizo; true = permitido. */
    private static boolean allowed(ServerPlayer p, SpellRarity rarity, CastSource source) {
        SpellAt sa = spellOf(rarity);
        return allowedAt(p, sa.spell(), sa.level(), source);
    }

    private static boolean allowedAt(ServerPlayer p, AbstractSpell spell, int level, CastSource source) {
        SpellPreCastEvent ev = new SpellPreCastEvent(p, spell.getSpellId(), level, spell.getSchoolType(), source);
        return !MinecraftForge.EVENT_BUS.post(ev);
    }

    private static boolean allowed(ServerPlayer p, SpellRarity rarity) {
        return allowed(p, rarity, CastSource.SCROLL);
    }

    private static void expectAccess(GameTestHelper h, ServerPlayer p, SpellRarity maxAllowed, String ctx) {
        for (SpellRarity r : SpellRarity.values()) {
            boolean expected = maxAllowed != null && r.compareTo(maxAllowed) <= 0;
            boolean actual = allowed(p, r);
            if (expected != actual) {
                h.fail(ctx + ": rareza " + r + " esperado=" + expected + " obtenido=" + actual);
            }
        }
    }

    private static int run(ServerPlayer p, String cmd) {
        CommandSourceStack src = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        return p.getServer().getCommands().performPrefixedCommand(src, cmd);
    }

    // ---------- tests ----------

    @GameTest(template = T, batch = "irr_default")
    public static void defaultBlocksEverything(GameTestHelper h) {
        ServerPlayer p = player(h);
        expectAccess(h, p, null, "config por defecto");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_disabled")
    public static void masterToggleDisablesRestriction(GameTestHelper h) {
        ServerPlayer p = player(h);
        RarityConfig.ENABLED.set(false);
        expectAccess(h, p, SpellRarity.LEGENDARY, "enabled=false");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_personal")
    public static void personalUnlockIncludesLowerTiers(GameTestHelper h) {
        ServerPlayer p = player(h);
        RarityAccess.setPersonal(p, SpellRarity.RARE);
        expectAccess(h, p, SpellRarity.RARE, "personal=RARE");
        RarityAccess.setPersonal(p, SpellRarity.LEGENDARY);
        expectAccess(h, p, SpellRarity.LEGENDARY, "personal=LEGENDARY (sin EPIC explícito)");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_global")
    public static void globalToggleOnAndOff(GameTestHelper h) {
        ServerPlayer p = player(h);
        RarityAccess.setPersonal(p, SpellRarity.UNCOMMON);
        RarityConfig.GLOBAL_UNLOCKS.get(SpellRarity.EPIC).set(true);
        expectAccess(h, p, SpellRarity.EPIC, "global EPIC on");
        RarityConfig.GLOBAL_UNLOCKS.get(SpellRarity.EPIC).set(false);
        expectAccess(h, p, SpellRarity.UNCOMMON, "global EPIC off -> vuelve al personal");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_list")
    public static void configListByNameAndUuid(GameTestHelper h) {
        ServerPlayer p = player(h);
        RarityConfig.INDIVIDUAL_UNLOCKS.get(SpellRarity.RARE).set(List.of(p.getGameProfile().getName().toUpperCase()));
        expectAccess(h, p, SpellRarity.RARE, "lista por nombre (sin distinguir mayúsculas)");
        RarityConfig.INDIVIDUAL_UNLOCKS.get(SpellRarity.LEGENDARY).set(List.of(p.getUUID().toString()));
        expectAccess(h, p, SpellRarity.LEGENDARY, "lista por UUID");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_commands")
    public static void commandsGrantRevokeSetReset(GameTestHelper h) {
        ServerPlayer p = player(h);
        run(p, "spellrarity grant @s epic");
        h.assertTrue(RarityAccess.getPersonal(p) == SpellRarity.EPIC, "grant epic");
        run(p, "spellrarity grant @s uncommon");
        h.assertTrue(RarityAccess.getPersonal(p) == SpellRarity.EPIC, "grant inferior no baja el desbloqueo");
        run(p, "spellrarity revoke @s rare");
        h.assertTrue(RarityAccess.getPersonal(p) == SpellRarity.UNCOMMON, "revoke rare -> uncommon");
        run(p, "spellrarity set @s legendary");
        h.assertTrue(RarityAccess.getPersonal(p) == SpellRarity.LEGENDARY, "set legendary");
        h.assertTrue(run(p, "spellrarity get @s") == 5, "get devuelve 5 para legendary");
        run(p, "spellrarity set @s none");
        h.assertTrue(RarityAccess.getPersonal(p) == null, "set none");
        run(p, "spellrarity grant @s rare");
        run(p, "spellrarity reset @s");
        h.assertTrue(RarityAccess.getPersonal(p) == null, "reset");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_check")
    public static void checkCommandForExecuteStore(GameTestHelper h) {
        ServerPlayer p = player(h);
        RarityAccess.setPersonal(p, SpellRarity.RARE);
        h.assertTrue(run(p, "spellrarity check @s rare") == 1, "check rare debe pasar");
        h.assertTrue(run(p, "spellrarity check @s epic") == 0, "check epic debe fallar");
        // Integración con execute: guarda 1/0 en un scoreboard
        run(p, "scoreboard objectives add irr_test dummy");
        run(p, "execute store success score @s irr_test run spellrarity check @s epic");
        int score = p.getScoreboard().getOrCreatePlayerScore(p.getScoreboardName(),
                p.getScoreboard().getObjective("irr_test")).getScore();
        h.assertTrue(score == 0, "execute store success con epic bloqueado debe dar 0, dio " + score);
        run(p, "scoreboard objectives remove irr_test");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_permission")
    public static void nonOpsCannotGrant(GameTestHelper h) {
        ServerPlayer p = player(h);
        CommandSourceStack src = p.createCommandSourceStack().withPermission(0).withSuppressedOutput();
        p.getServer().getCommands().performPrefixedCommand(src, "spellrarity grant @s legendary");
        h.assertTrue(RarityAccess.getPersonal(p) == null, "un jugador sin permisos no debe poder auto-otorgarse rarezas");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_cmdcast")
    public static void castCommandBypassToggle(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.assertTrue(allowed(p, SpellRarity.LEGENDARY, CastSource.COMMAND), "/cast ignorado por defecto");
        RarityConfig.RESTRICT_COMMAND_CASTS.set(true);
        h.assertFalse(allowed(p, SpellRarity.LEGENDARY, CastSource.COMMAND), "/cast restringido con restrictCommandCasts=true");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_basis")
    public static void rarityBasisSpellMinRarity(GameTestHelper h) {
        ServerPlayer p = player(h);
        AbstractSpell firebolt = SpellRegistry.FIREBOLT_SPELL.get();
        int max = firebolt.getMaxLevel();
        h.assertTrue(firebolt.getRarity(1) == SpellRarity.COMMON && firebolt.getRarity(max) == SpellRarity.LEGENDARY,
                "se esperaba firebolt COMMON en nivel 1 y LEGENDARY en nivel " + max);
        RarityAccess.setPersonal(p, SpellRarity.COMMON);
        h.assertFalse(allowedAt(p, firebolt, max, CastSource.SCROLL),
                "CAST_LEVEL: firebolt en nivel máximo (LEGENDARY) debe bloquearse con solo COMMON");
        RarityConfig.RARITY_BASIS.set(RarityConfig.RarityBasis.SPELL_MIN_RARITY);
        h.assertTrue(allowedAt(p, firebolt, max, CastSource.SCROLL),
                "SPELL_MIN_RARITY: firebolt a cualquier nivel debe permitirse con COMMON");
        RarityAccess.setPersonal(p, null);
        h.assertFalse(allowedAt(p, firebolt, 1, CastSource.SCROLL),
                "SPELL_MIN_RARITY: sin desbloqueos sigue bloqueado");
        cleanup(h, p);
        h.succeed();
    }

    @GameTest(template = T, batch = "irr_death")
    public static void personalUnlockSurvivesRespawn(GameTestHelper h) {
        ServerPlayer p = player(h);
        RarityAccess.setPersonal(p, SpellRarity.EPIC);
        ServerPlayer respawned = h.getLevel().getServer().getPlayerList().respawn(p, false);
        h.assertTrue(RarityAccess.getPersonal(respawned) == SpellRarity.EPIC,
                "tras reaparecer el desbloqueo debería seguir en EPIC, es " + RarityAccess.getPersonal(respawned));
        cleanup(h, respawned);
        h.succeed();
    }

    /** Lanzamiento real a través de Iron's Spellbooks (no solo el evento). */
    @GameTest(template = T, batch = "irr_realcast")
    public static void realCastIsBlockedThenAllowed(GameTestHelper h) {
        ServerPlayer p = player(h);
        AbstractSpell firebolt = SpellRegistry.FIREBOLT_SPELL.get();
        int lvl = 1;
        SpellRarity rarity = firebolt.getRarity(lvl);
        boolean blocked = firebolt.attemptInitiateCast(ItemStack.EMPTY, lvl, h.getLevel(), p, CastSource.SCROLL, false, "mainhand");
        h.assertFalse(blocked, "firebolt (" + rarity + ") debería estar bloqueado sin desbloqueos");
        RarityAccess.setPersonal(p, rarity);
        boolean ok = firebolt.attemptInitiateCast(ItemStack.EMPTY, lvl, h.getLevel(), p, CastSource.SCROLL, false, "mainhand");
        h.assertTrue(ok, "firebolt (" + rarity + ") debería lanzarse tras desbloquear " + rarity);
        cleanup(h, p);
        h.succeed();
    }

    /**
     * Integración con Questlog: completa una quest cuya recompensa es
     * "/spellrarity grant @s epic" y comprueba que se aplicó.
     * Las quests las copia a run/config/questlog/quests la tarea de Gradle prepareTestRun.
     */
    private static void questGrantsEpic(GameTestHelper h, String questId) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("questlog")) {
            h.fail("Questlog no está cargado: ejecuta scripts/descargar-dependencias.sh");
            return;
        }
        ServerPlayer p = player(h);
        run(p, "questlog reload");
        run(p, "questlog progress complete " + questId + " @s");
        h.succeedWhen(() -> {
            if (RarityAccess.getPersonal(p) != SpellRarity.EPIC) {
                h.fail(questId + ": la recompensa no otorgó EPIC (personal=" + RarityAccess.getPersonal(p) + ")");
            }
            if (!allowed(p, SpellRarity.EPIC) || allowed(p, SpellRarity.LEGENDARY)) {
                h.fail(questId + ": tras la quest debería poder usar EPIC pero no LEGENDARY");
            }
            cleanup(h, p);
        });
    }

    @GameTest(template = T, batch = "irr_questlog", timeoutTicks = 100)
    public static void questlogRewardGrantsRarity(GameTestHelper h) {
        questGrantsEpic(h, "questlog:irr_test_unlock_epic");
    }

    /** El ejemplo que se documenta en el README (examples/questlog/quests/unlock_epic_spells.json). */
    @GameTest(template = T, batch = "irr_questlog_example", timeoutTicks = 100)
    public static void questlogReadmeExampleWorks(GameTestHelper h) {
        questGrantsEpic(h, "questlog:unlock_epic_spells");
    }
}

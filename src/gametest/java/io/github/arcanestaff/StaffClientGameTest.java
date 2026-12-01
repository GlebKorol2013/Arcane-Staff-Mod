package io.github.arcanestaff;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.arcanestaff.client.SpellMenu;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StaffClientGameTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("ArcaneStaffClientGameTest");
    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            client.options.renderDistance().set(2);
            client.options.simulationDistance().set(5);
            client.options.cloudStatus().set(CloudStatus.OFF);
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true)
                .adjustSettings(settings -> {
                    settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    settings.setAllowCommands(true);
                }).create()) {
            context.waitFor(client -> client.player != null && client.level != null);
            LOG.info("Test world and client joined");
            var input = context.getInput();
            TestServerContext server = world.getServer();

            // With an empty hand, Tab remains available for Minecraft's normal player list.
            input.pressKey(InputConstants.KEY_TAB);
            context.waitTicks(3);
            context.runOnClient(client -> require(client.gui.screen() == null, "Tab opened the spell menu without a staff"));
            context.runOnClient(client -> require(client.getModelManager().getItemModel(ArcaneStaff.id("staff"))
                    != client.getModelManager().getItemModel(ArcaneStaff.id("not_a_real_item")), "Staff item model was not baked"));
            context.runOnClient(client -> require(client.getModelManager().getItemModel(ArcaneStaff.JADE_STONE_KEY.identifier())
                    != client.getModelManager().getItemModel(ArcaneStaff.id("not_a_real_item")), "Jade stone item model was not baked"));

            server.runCommand("give @p arcane_staff:staff");
            server.runCommand("execute at @p run fill ~-8 ~-1 ~-8 ~8 ~-1 ~8 minecraft:obsidian");
            server.runCommand("execute at @p run fill ~-8 ~ ~-8 ~8 ~4 ~8 minecraft:air");
            server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
            server.runCommand("execute at @p run setblock ~ ~1 ~6 minecraft:obsidian");
            context.waitFor(client -> client.player != null && client.player.getMainHandItem().is(ArcaneStaff.STAFF));

            input.pressKey(InputConstants.KEY_TAB);
            context.waitForScreen(SpellMenu.class);
            LOG.info("Tab opened the spell menu");
            context.takeScreenshot("arcane-staff-menu");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            context.runOnClient(client -> require(client.player.getMainHandItem().get(ArcaneStaff.MODE) == null,
                    "Esc committed a mode selection"));

            input.pressKey(InputConstants.KEY_TAB);
            context.waitForScreen(SpellMenu.class);
            input.pressKey(InputConstants.KEY_1);
            waitForMode(context, SpellMode.LIGHTNING);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            waitForCast(server);
            LOG.info("Lightning cast by mouse input");
            waitForCooldown(context);

            input.pressKey(InputConstants.KEY_TAB);
            context.waitForScreen(SpellMenu.class);
            // Click the fire card in window coordinates (not scaled GUI coordinates).
            double[] cursor = context.computeOnClient(client -> {
                AbstractWidget fire = (AbstractWidget) client.gui.screen().children().get(1);
                return new double[]{(fire.getX() + fire.getWidth() * 0.5) * client.getWindow().getWidth() / client.getWindow().getGuiScaledWidth(),
                        (fire.getY() + fire.getHeight() * 0.5) * client.getWindow().getHeight() / client.getWindow().getGuiScaledHeight()};
            });
            input.setCursorPos(cursor[0], cursor[1]);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            waitForMode(context, SpellMode.FIRE);
            input.pressKey(InputConstants.KEY_G);
            context.waitTicks(3);
            server.runOnServer(mc -> require(Clones.activeCount(mc.getPlayerList().getPlayers().getFirst()) == 0,
                    "G summoned in fire mode"));
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            waitForCast(server);
            LOG.info("Fire cast by mouse input after clicking its menu card");
            waitForCooldown(context);

            input.pressKey(InputConstants.KEY_TAB);
            context.waitForScreen(SpellMenu.class);
            input.pressKey(InputConstants.KEY_3);
            waitForMode(context, SpellMode.CLONES);
            input.pressKey(InputConstants.KEY_G);
            server.waitFor(mc -> Clones.activeCount(mc.getPlayerList().getPlayers().getFirst()) == 1);
            LOG.info("G summoned a tracked clone");

            // All three client renderers must work, even if the preceding random summon picked only one.
            server.runOnServer(mc -> {
                ServerPlayer owner = mc.getPlayerList().getPlayers().getFirst();
                mc.overworld().getEntities(Clones.ZOMBIE, e -> true).forEach(e -> e.discard());
                mc.overworld().getEntities(Clones.CHICKEN, e -> true).forEach(e -> e.discard());
                mc.overworld().getEntities(Clones.CREEPER, e -> true).forEach(e -> e.discard());
                for (Clones.Kind kind : Clones.Kind.values()) require(Clones.spawn(owner, kind) != null, "Render setup failed for " + kind);
            });
            context.waitFor(client -> client.level != null && client.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    client.player.getBoundingBox().inflate(8.0), e -> e instanceof BoundClone).size() == 3);
            context.waitTicks(10);
            LOG.info("All three clone renderers and keybinds passed");
        }
    }

    private static void waitForMode(ClientGameTestContext context, SpellMode mode) {
        context.waitForScreen(null);
        context.waitFor(client -> client.player != null && client.player.getMainHandItem().get(ArcaneStaff.MODE) == mode);
    }

    private static void waitForCast(TestServerContext server) {
        server.waitFor(mc -> {
            ServerPlayer caster = mc.getPlayerList().getPlayers().getFirst();
            return caster.getCooldowns().isOnCooldown(caster.getMainHandItem());
        });
    }

    private static void waitForCooldown(ClientGameTestContext context) {
        context.waitFor(client -> client.player != null && !client.player.getCooldowns().isOnCooldown(client.player.getMainHandItem()));
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}

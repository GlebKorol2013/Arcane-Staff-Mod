package io.github.arcanestaff.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.arcanestaff.ArcaneStaff;
import io.github.arcanestaff.Clones;
import io.github.arcanestaff.SpellMode;
import io.github.arcanestaff.SpellPackets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ChickenRenderer;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.world.item.ItemStack;

public final class ArcaneStaffClient implements ClientModInitializer {
    private static KeyMapping menu;
    private static KeyMapping summon;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Clones.ZOMBIE, ZombieRenderer::new);
        EntityRendererRegistry.register(Clones.CHICKEN, ChickenRenderer::new);
        EntityRendererRegistry.register(Clones.CREEPER, CreeperRenderer::new);

        KeyMapping.Category category = KeyMapping.Category.register(ArcaneStaff.id("spells"));
        menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcane_staff.menu", InputConstants.KEY_TAB, category));
        summon = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcane_staff.summon", InputConstants.KEY_G, category));
        ClientTickEvents.END_CLIENT_TICK.register(ArcaneStaffClient::endTick);
    }

    private static void endTick(Minecraft client) {
        boolean open = consumeClicks(menu);
        boolean call = consumeClicks(summon);
        ItemStack staff = heldStaff(client);
        if (client.gui.screen() != null || staff.isEmpty()) return;
        if (open && ClientPlayNetworking.canSend(SpellPackets.Select.TYPE)) {
            client.gui.setScreen(new SpellMenu(staff.get(ArcaneStaff.MODE)));
        } else if (call && staff.get(ArcaneStaff.MODE) == SpellMode.CLONES) {
            sendCast(client, staff, true);
        }
    }

    private static boolean consumeClicks(KeyMapping key) {
        boolean clicked = false;
        while (key.consumeClick()) clicked = true;
        return clicked;
    }

    static KeyMapping summonBinding() { return summon; }

    private static ItemStack heldStaff(Minecraft client) {
        if (client.player == null || client.player.isSpectator() || !client.player.isAlive()) return ItemStack.EMPTY;
        ItemStack stack = client.player.getMainHandItem();
        return stack.is(ArcaneStaff.STAFF) ? stack : ItemStack.EMPTY;
    }

    public static boolean replacesAttack(Minecraft client) {
        SpellMode mode = heldStaff(client).get(ArcaneStaff.MODE);
        return client.gui.screen() == null && (mode == SpellMode.LIGHTNING || mode == SpellMode.FIRE)
                && ClientPlayNetworking.canSend(SpellPackets.Cast.TYPE);
    }

    public static void castFromAttack(Minecraft client) {
        if (client.gameMode != null) client.gameMode.stopDestroyBlock();
        sendCast(client, heldStaff(client), false);
    }

    static void selectMode(Minecraft client, SpellMode mode) {
        if (!heldStaff(client).isEmpty() && ClientPlayNetworking.canSend(SpellPackets.Select.TYPE)) {
            ClientPlayNetworking.send(new SpellPackets.Select(mode));
        }
    }

    private static void sendCast(Minecraft client, ItemStack staff, boolean summonTrigger) {
        if (!staff.isEmpty() && client.player != null && !client.player.isUsingItem()
                && !client.player.getCooldowns().isOnCooldown(staff)
                && ClientPlayNetworking.canSend(SpellPackets.Cast.TYPE)) {
            ClientPlayNetworking.send(new SpellPackets.Cast(summonTrigger));
        }
    }
}

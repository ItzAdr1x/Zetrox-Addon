package com.example.addon.modules.combat;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public class AutoInvTotem extends Module {

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public boolean sendToggleMsg() { return false; }

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .description("Ticks to wait before moving the totem.")
        .defaultValue(2)
        .min(0)
        .sliderMax(20)
        .build()
    );

    private int timer = 0;

    public AutoInvTotem() {
        super(AddonTemplate.COMBAT, "auto-inv-totem", "Moves totem to offhand automatically when inventory is open.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.interactionManager == null) return;

        // Nur aktiv wenn Inventar (E) offen ist
        if (!(mc.currentScreen instanceof InventoryScreen)) {
            timer = 0;
            return;
        }

        // Offhand hat bereits Totem
        if (mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            timer = 0;
            return;
        }

        // Delay abwarten
        if (timer < delay.get()) {
            timer++;
            return;
        }

        // Totem im Inventar suchen (Slots 9-44)
        for (int i = 9; i < 45; i++) {
            if (mc.player.getInventory().getStack(i).getItem() != Items.TOTEM_OF_UNDYING) continue;

            int syncId = mc.player.playerScreenHandler.syncId;

            // Totem aufnehmen
            mc.interactionManager.clickSlot(syncId, i, 0, SlotActionType.PICKUP, mc.player);

            // In Offhand legen (Slot 45)
            mc.interactionManager.clickSlot(syncId, 45, 0, SlotActionType.PICKUP, mc.player);

            // Falls noch ein Item im Cursor war, zurücklegen
            if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                mc.interactionManager.clickSlot(syncId, i, 0, SlotActionType.PICKUP, mc.player);
            }

            timer = 0;
            break;
        }
    }

    @Override
    public String getInfoString() {
        if (mc.player == null) return null;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (mc.player.getInventory().getStack(i).getItem() == Items.TOTEM_OF_UNDYING)
                count += mc.player.getInventory().getStack(i).getCount();
        }
        return count + " totems";
    }
}

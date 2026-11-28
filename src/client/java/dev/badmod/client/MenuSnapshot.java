package dev.badmod.client;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import dev.badmod.core.MenuParser;
import dev.badmod.core.ItemIdentity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class MenuSnapshot {
    private static final ItemIdentity IDENTITIES = new ItemIdentity();
    public static JsonObject read(AbstractContainerScreen<?> screen) {
        Minecraft mc=Minecraft.getInstance();
        JsonObject root=new JsonObject();
        root.addProperty("title", screen.getTitle().getString());
        root.addProperty("screenClass",screen.getClass().getName());
        root.addProperty("menuClass",screen.getMenu().getClass().getName());
        root.addProperty("containerId",screen.getMenu().containerId);
        root.addProperty("guiWidth",screen.width);
        root.addProperty("guiHeight",screen.height);
        var kind=MenuParser.kind(screen.getTitle().getString());
        root.addProperty("candidateKind",kind.name());
        JsonArray slots=new JsonArray();
        for (var slot:screen.getMenu().slots) {
            // Only the server menu. Do not collect the player's inventory/hotbar.
            if (slot.container instanceof Inventory) continue;
            JsonObject item=new JsonObject();
            item.addProperty("slot",slot.index);
            item.addProperty("containerSlot",slot.getContainerSlot());
            item.addProperty("x",slot.x);item.addProperty("y",slot.y);
            ItemStack stack=slot.getItem();
            item.addProperty("empty",stack.isEmpty());
            if (!stack.isEmpty()) {
                item.addProperty("name",stack.getHoverName().getString());
                item.addProperty("count",stack.getCount());
                item.addProperty("minecraftId",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                List<String> lore=lore(stack);
                JsonArray lines=new JsonArray();lore.forEach(lines::add);item.add("lore",lines);
                item.addProperty("candidateRunState",MenuParser.runState(lore).name());
                MenuParser.cost(lore).ifPresent(cost -> {
                    item.addProperty("candidateCoinCost",cost.coins());
                    item.addProperty("candidateRequiresKey",cost.requiresKey());
                });
                if ((kind==MenuParser.Kind.RUN_CHESTS && MenuParser.chestName(stack.getHoverName().getString()))
                    || (kind==MenuParser.Kind.SINGLE_CHEST && stack.getHoverName().getString().equals("Open Reward Chest"))) {
                    JsonArray loot=new JsonArray();
                    try {
                        for (var entry:MenuParser.runChestLoot(lore)) {
                            JsonObject row=new JsonObject();row.addProperty("name",entry.name());
                            row.addProperty("quantity",entry.quantity());
                            IDENTITIES.fromLore(entry.name()+" x"+entry.quantity()).ifPresent(identity -> row.addProperty("candidateItemKey",identity.key()));
                            loot.add(row);
                        }
                        item.add("candidateLoot",loot);
                    } catch (RuntimeException e) { item.addProperty("parseError",e.toString()); }
                }
                var custom=stack.get(DataComponents.CUSTOM_DATA);
                if (custom!=null) item.addProperty("customDataSnbt",custom.copyTag().toString());
                if (mc.getConnection()!=null) {
                    try {
                        var ops=mc.getConnection().registryAccess().createSerializationContext(JsonOps.INSTANCE);
                        var encoded=ItemStack.CODEC.encodeStart(ops,stack);
                        encoded.result().ifPresent(value -> {
                            item.add("itemStack",value);
                            if (value.isJsonObject()) {
                                JsonObject components=value.getAsJsonObject().getAsJsonObject("components");
                                JsonObject data=components==null ? null : components.getAsJsonObject("minecraft:custom_data");
                                IDENTITIES.fromItem(stack.getHoverName().getString(),stack.getCount(),data).ifPresent(identity -> {
                                    item.addProperty("candidateItemKey",identity.key());
                                    item.addProperty("candidateItemQuantity",identity.quantity());
                                });
                            }
                        });
                        encoded.error().ifPresent(error -> item.addProperty("codecError",error.message()));
                    } catch (RuntimeException e) { item.addProperty("codecError",e.toString()); }
                }
            }
            slots.add(item);
        }
        root.add("slots",slots);
        return root;
    }
    public static List<String> lore(ItemStack stack) {
        var lore=stack.get(DataComponents.LORE);
        return lore==null ? List.of() : lore.lines().stream().map(c -> c.getString()).toList();
    }
}

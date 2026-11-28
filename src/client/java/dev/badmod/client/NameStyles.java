package dev.badmod.client;

import dev.badmod.core.MenuParser;
import dev.badmod.data.Catalog;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Item colors from Good Mod; chest colors verified against captured menu components. */
public final class NameStyles {
    private NameStyles() {}
    public static int color(Component name) {
        return name.<Integer>visit((style,text)->!text.isBlank()&&style.getColor()!=null
            ?java.util.Optional.of(style.getColor().getValue()):java.util.Optional.empty(),
            net.minecraft.network.chat.Style.EMPTY).orElse(0xFFFFFF);
    }
    public static MutableComponent item(Catalog.Item item) {
        return Component.literal(item.name()).withStyle(style->style.withColor(item.color())
            .withBold(item.id().startsWith("ENCHANTMENT_ULTIMATE_")));
    }
    public static MutableComponent chest(String name) {
        int color=switch(MenuParser.plain(name).replace(" Chest","")) {
            case "Gold"->0xFFAA00;
            case "Diamond"->0x55FFFF;
            case "Emerald"->0x00AA00;
            case "Obsidian"->0xAA00AA;
            case "Bedrock"->0x555555;
            default->0xFFFFFF;
        };
        return Component.literal(name).withStyle(style->style.withColor(color));
    }
}

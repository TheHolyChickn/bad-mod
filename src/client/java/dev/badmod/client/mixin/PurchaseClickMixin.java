package dev.badmod.client.mixin;
import dev.badmod.client.BadMod;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MultiPlayerGameMode.class)
public abstract class PurchaseClickMixin {
    @Inject(method="handleContainerInput",at=@At("HEAD"))
    private void badmod$beforeClick(int containerId,int slot,int button,ContainerInput action,Player player,CallbackInfo ci){BadMod.click(containerId,slot);}
}

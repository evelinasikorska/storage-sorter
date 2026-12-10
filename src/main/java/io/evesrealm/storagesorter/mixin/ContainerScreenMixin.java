package io.evesrealm.storagesorter.mixin;

import io.evesrealm.storagesorter.StorageSorter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerScreenMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;

    @Inject(method = "extractContents", at = @At("RETURN"))
    private void storageSorter$drawSlotOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                               float delta, CallbackInfo callback) {
        StorageSorter.drawSelectedSlots((AbstractContainerScreen<?>) (Object) this, graphics, leftPos, topPos);
    }
}

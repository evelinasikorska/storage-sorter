package io.evesrealm.storagesorter.mixin;

import io.evesrealm.storagesorter.StorageSorter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void storageSorter$afterContainerContent(ClientboundContainerSetContentPacket packet, CallbackInfo callback) {
        // The vanilla handler has applied this update to the open menu on the client thread.
        StorageSorter.onContainerSynchronized(Minecraft.getInstance(), packet.containerId(), packet.items().size());
    }
}

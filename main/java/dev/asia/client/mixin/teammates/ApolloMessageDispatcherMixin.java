package dev.asia.client.mixin.teammates;

import com.google.protobuf.Any;
import dev.asia.client.teammates.Teammates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.kztmc.mc.coolite.ApolloMessageDispatcher", remap = false)
public abstract class ApolloMessageDispatcherMixin {
    @Inject(method = "handle", at = @At("TAIL"), remap = false)
    private static void asia$handleTeammateMessage(Any message, CallbackInfo ci) {
        Teammates.handle(message);
    }
}

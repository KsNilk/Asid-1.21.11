/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.mixin.chatheads;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.authlib.GameProfile;
import dev.asia.client.chatheads.ChatHeads;
import net.minecraft.client.network.message.MessageHandler;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.network.message.MessageType;
import net.minecraft.network.message.SignedMessage;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;

import java.time.Instant;
import java.util.UUID;

@Mixin(MessageHandler.class)
public abstract class MessageHandlerMixin {
    @WrapMethod(method = "processChatMessageInternal")
    private boolean asid$playerChatSender(MessageType.Parameters parameters, SignedMessage message, Text decorated,
                                         GameProfile profile, boolean secureOnly, Instant receivedAt, Operation<Boolean> original) {
        ChatHeads.MessageContext previous = ChatHeads.pushContext(message.getSender(), false);
        try {
            return original.call(parameters, message, decorated, profile, secureOnly, receivedAt);
        } finally {
            ChatHeads.restoreContext(previous);
        }
    }

    @WrapMethod(method = "method_45745")
    private boolean asid$profilelessSender(MessageType.Parameters parameters, Text message, Instant receivedAt, Operation<Boolean> original) {
        ChatHeads.MessageContext previous = ChatHeads.pushContext(null, false);
        try {
            return original.call(parameters, message, receivedAt);
        } finally {
            ChatHeads.restoreContext(previous);
        }
    }

    @WrapMethod(method = "method_53489")
    private boolean asid$unverifiedSender(MessageSignatureData signature, UUID sender, MessageType.Parameters parameters,
                                         Operation<Boolean> original) {
        ChatHeads.MessageContext previous = ChatHeads.pushContext(sender, false);
        try {
            return original.call(signature, sender, parameters);
        } finally {
            ChatHeads.restoreContext(previous);
        }
    }

    @WrapMethod(method = "onGameMessage")
    private void asid$systemMessageSender(Text message, boolean overlay, Operation<Void> original) {
        ChatHeads.MessageContext previous = ChatHeads.pushContext(null, true);
        try {
            original.call(message, overlay);
        } finally {
            ChatHeads.restoreContext(previous);
        }
    }
}

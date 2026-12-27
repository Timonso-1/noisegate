package dev.timonso.noisegate.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.timonso.noisegate.chat.ChatTabs;
import dev.timonso.noisegate.chat.FilterableChat;
import dev.timonso.noisegate.chat.MessagePipeline;
import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements FilterableChat {

    @Shadow
    @Final
    private List<GuiMessage> allMessages;

    @Shadow
    private void refreshTrimmedMessages() {
        throw new AssertionError();
    }

    /** Every message passes through here, no matter if a player, the server or a mod sent it. */
    @WrapMethod(method = "addMessage")
    private void noisegate$filterMessage(
        Component contents,
        @Nullable MessageSignature signature,
        GuiMessageSource source,
        @Nullable GuiMessageTag tag,
        Operation<Void> original
    ) {
        boolean fromPlayer = source == GuiMessageSource.PLAYER;
        MessagePipeline.Output output = MessagePipeline.process(this, contents, fromPlayer, tag);
        if (output != null) {
            original.call(output.getContent(), signature, source, output.getTag());
        }
    }

    /** Leaves out the lines that do not belong to the selected tab. The message itself stays stored. */
    @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
    private void noisegate$applyTab(GuiMessage message, CallbackInfo ci) {
        if (!ChatTabs.shows(message.content())) {
            ci.cancel();
        }
    }

    @Override
    public List<GuiMessage> noisegateMessages() {
        return this.allMessages;
    }

    @Override
    public void noisegateRefresh() {
        this.refreshTrimmedMessages();
    }
}

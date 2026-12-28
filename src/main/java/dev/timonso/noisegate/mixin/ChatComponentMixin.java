package dev.timonso.noisegate.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.timonso.noisegate.chat.ChatHistory;
import dev.timonso.noisegate.chat.ChatTabs;
import dev.timonso.noisegate.chat.ChatWindows;
import dev.timonso.noisegate.chat.FilterableChat;
import dev.timonso.noisegate.chat.MessagePipeline;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
    @Final
    private List<GuiMessage.Line> trimmedMessages;

    @Shadow
    private int chatScrollbarPos;

    @Shadow
    public abstract int getLinesPerPage();

    @Shadow
    private int getLineHeight() {
        throw new AssertionError();
    }

    @Shadow
    private int getWidth() {
        throw new AssertionError();
    }

    @Shadow
    private double getScale() {
        throw new AssertionError();
    }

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
    /** Raises the limit of 100 for received messages, their lines and the messages you sent yourself. */
    @ModifyExpressionValue(
        method = {"addMessageToDisplayQueue", "addMessageToQueue", "addRecentChat"},
        at = @At(value = "CONSTANT", args = "intValue=100")
    )
    private int noisegate$keepMore(int usual) {
        return ChatHistory.lineLimit(usual);
    }

    @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
    private void noisegate$applyTab(GuiMessage message, CallbackInfo ci) {
        if (!ChatTabs.shows(message.content())) {
            ci.cancel();
        }
    }

    @Inject(method = "clearMessages", at = @At("HEAD"))
    private void noisegate$clearWindows(CallbackInfo ci) {
        MessagePipeline.reset();
    }

    /** Messages were added, deleted or filtered differently. */
    @Inject(method = "refreshTrimmedMessages", at = @At("HEAD"))
    private void noisegate$refreshWindows(CallbackInfo ci) {
        ChatWindows.onHistoryChanged();
    }

    /** Leaves out Minecraft's own chat if the player has moved it. */
    @Inject(
        method = {
            "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;III"
                + "Lnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I"
                + "Lnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
        },
        at = @At("HEAD"),
        cancellable = true
    )
    private void noisegate$replaceMainChat(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        if (ChatWindows.replacesMainChat()) {
            ChatWindows.draw(graphics);
            ci.cancel();
        }
    }

    @Inject(method = "scrollChat", at = @At("HEAD"), cancellable = true)
    private void noisegate$scrollMainChat(int amount, CallbackInfo ci) {
        if (ChatWindows.replacesMainChat()) {
            ChatWindows.scrollMainChat(amount);
            ci.cancel();
        }
    }

    /** The first signature belongs to Minecraft 26.3, the second one to 26.4. */
    @Inject(
        method = {
            "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;III"
                + "Lnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
            "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I"
                + "Lnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
        },
        at = @At("TAIL")
    )
    private void noisegate$drawWindows(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        ChatWindows.draw(graphics);
    }

    /**
     * Makes links and commands work in the windows as they do in the normal chat.
     * Runs first, so the position and scale of the normal chat cannot affect the windows.
     */
    @Inject(method = "captureClickableText", at = @At("HEAD"), cancellable = true)
    private void noisegate$addClickableText(CallbackInfo ci, @Local(argsOnly = true) ActiveTextCollector collector) {
        ChatWindows.collectClickable(collector);
        if (ChatWindows.replacesMainChat()) {
            ci.cancel();
        }
    }

    @Override
    public List<GuiMessage> noisegateMessages() {
        return this.allMessages;
    }

    /** Follows the way Minecraft places the lines of the open chat: from 40 pixels above the bottom edge upwards. */
    @Override
    public @Nullable GuiMessage noisegateMessageAt(double x, double y) {
        double scale = this.getScale();
        int lineHeight = this.getLineHeight();
        if (scale <= 0.0 || lineHeight <= 0) {
            return null;
        }
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        double fromBottom = Math.floor((screenHeight - 40) / scale) - y / scale;
        if (x < 0.0 || x / scale > Math.ceil(this.getWidth() / scale) + 12.0 || fromBottom < 0.0) {
            return null;
        }
        int line = (int) (fromBottom / lineHeight);
        if (line >= Math.min(this.getLinesPerPage(), this.trimmedMessages.size() - this.chatScrollbarPos)) {
            return null;
        }
        return this.trimmedMessages.get(this.chatScrollbarPos + line).parent();
    }

    /** Much cheaper than rebuilding all lines, which matters with a long history. */
    @Override
    public void noisegateRemove(int index) {
        GuiMessage removed = this.allMessages.remove(index);
        this.trimmedMessages.removeIf(line -> line.parent() == removed);
    }

    @Override
    public void noisegateRefresh() {
        this.refreshTrimmedMessages();
    }
}

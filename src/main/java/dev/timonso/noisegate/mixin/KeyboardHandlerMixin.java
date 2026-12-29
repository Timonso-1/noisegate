package dev.timonso.noisegate.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.timonso.noisegate.chat.DeckHotkeys;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the deck about pressed keys. Key mappings would not work, as every button can have any key. */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void noisegate$deckHotkey(long window, int action, KeyEvent event, CallbackInfo info) {
        if (action == InputConstants.PRESS) {
            DeckHotkeys.pressed(event);
        }
    }
}

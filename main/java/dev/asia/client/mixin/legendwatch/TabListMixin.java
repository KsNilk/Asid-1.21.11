package dev.asia.client.mixin.legendwatch;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.asia.client.legendwatch.util.LegendSuffixUtil;
import dev.asia.client.nickname.Nickname;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerListHud.class)
public class TabListMixin {

    @ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"))
    private Text appendLegendarySuffix(Text original, PlayerListEntry entry) {
        String username = entry.getProfile().name();
        return Nickname.player(LegendSuffixUtil.appendIfLegendary(original, username), entry.getProfile().id(), username);
    }
}

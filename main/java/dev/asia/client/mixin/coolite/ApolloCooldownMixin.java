package dev.asia.client.mixin.coolite;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.coolite.CooldownIconData;
import dev.asia.client.legendwatch.icons.LegendaryIcons;
import lunarclient.apollo.cooldown.v1.Schema.DisplayCooldownMessage;
import net.kztmc.mc.coolite.ApolloMessageDispatcher;
import net.kztmc.mc.coolite.CooldownEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

@Mixin(value = ApolloMessageDispatcher.class, remap = false)
public abstract class ApolloCooldownMixin {
    @ModifyExpressionValue(method = "handleDisplay",
        at = @At(value = "NEW", target = "net/kztmc/mc/coolite/CooldownEntry"), remap = false)
    private static CooldownEntry asia$attachIconData(CooldownEntry entry, DisplayCooldownMessage message) {
        ((CooldownIconData) entry).asia$setCustomModelData(message.getIcon().getItemStack().getCustomModelData());
        return entry;
    }

    @WrapOperation(method = "handleDisplay", at = @At(value = "INVOKE",
        target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"), remap = false)
    private static Object asia$putValidCooldown(Map<String, CooldownEntry> cooldowns, Object name, Object value,
                                                Operation<Object> put) {
        CooldownEntry entry = (CooldownEntry) value;
        if (entry.duration <= 0L) return null;
        String key = entry.name.length() + ":" + entry.name;
        if (asia$hasIndependentCooldowns(entry)) key += ":" + entry.duration;
        return put.call(cooldowns, key, entry);
    }

    @WrapOperation(method = "handleRemove", at = @At(value = "INVOKE",
        target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"), remap = false)
    private static Object asia$removeFirstDueCooldown(Map<String, CooldownEntry> cooldowns, Object name,
                                                       Operation<Object> remove) {
        // Apollo only sends a name. Match the first cooldown due for that name.
        return cooldowns.entrySet().stream()
            .filter(entry -> entry.getValue().name.equals(name))
            .min(Comparator.<Map.Entry<String, CooldownEntry>>comparingLong(entry ->
                entry.getValue().startTime + entry.getValue().duration).thenComparing(Map.Entry::getKey))
            .map(entry -> remove.call(cooldowns, entry.getKey()))
            .orElse(null);
    }

    @Unique
    private static boolean asia$hasIndependentCooldowns(CooldownEntry entry) {
        String artifact = LegendaryIcons.findLocalizedCanonicalName(entry.name);
        if ("Dragon Sceptre".equals(artifact) || "Armadillo Detonator".equals(artifact)) return true;

        int modelData = ((CooldownIconData) entry).asia$getCustomModelData();
        String itemId = entry.itemId.toLowerCase(Locale.ROOT);
        return modelData == 14 && (itemId.equals("minecraft:stone_sword") || itemId.equals("stone_sword"))
            || modelData == 5 && (itemId.equals("minecraft:crossbow") || itemId.equals("crossbow"));
    }
}

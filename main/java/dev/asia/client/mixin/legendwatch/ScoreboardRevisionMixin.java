package dev.asia.client.mixin.legendwatch;

import dev.asia.client.killtracker.KillTracker.SidebarRevision;
import net.minecraft.scoreboard.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Scoreboard.class)
public class ScoreboardRevisionMixin implements SidebarRevision {
    @Unique private long asia$sidebarRevision;

    @Override
    public long asia$getSidebarRevision() {
        return asia$sidebarRevision;
    }

    @Inject(method = {"updateScore", "onScoreHolderRemoved", "onScoreRemoved",
        "updateObjective", "updateExistingObjective", "updateRemovedObjective", "setObjectiveSlot",
        "updateScoreboardTeam", "updateRemovedTeam", "removeScoreHolderFromTeam(Ljava/lang/String;Lnet/minecraft/scoreboard/Team;)V"},
        at = @At("TAIL"))
    private void asia$recordSidebarMutation(CallbackInfo ci) {
        asia$sidebarRevision++;
    }

    @Inject(method = "addScoreHolderToTeam", at = @At("TAIL"))
    private void asia$recordTeamMembership(CallbackInfoReturnable<Boolean> cir) {
        asia$sidebarRevision++;
    }
}

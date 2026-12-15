package dev.talkmobs.mixin;

import dev.talkmobs.ai.AllyManager;
import dev.talkmobs.ai.FearManager;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEntity.class)
public abstract class MobEntityMixin {
    // Союзный моб никогда не выбирает целью своего хозяина и других союзников хозяина
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void talkmobs$noFriendlyFire(LivingEntity target, CallbackInfo ci) {
        if (target == null) return;
        MobEntity self = (MobEntity) (Object) this;
        if (AllyManager.areFriends(self, target) || FearManager.isScaredOf(self, target)) ci.cancel();
    }
}

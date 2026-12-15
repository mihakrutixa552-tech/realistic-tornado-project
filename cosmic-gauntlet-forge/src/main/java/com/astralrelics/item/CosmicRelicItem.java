package com.astralrelics.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class CosmicRelicItem extends Item {
    private final RelicPower power;

    public CosmicRelicItem(RelicPower power, Properties properties) {
        super(properties);
        this.power = power;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            activate(level, player);
        }
        player.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void activate(Level level, Player player) {
        switch (power) {
            case CHRONO -> slowNearby(level, player);
            case RIFT -> blink(level, player);
            case EMBER -> igniteNearby(level, player);
            case GRAVITY -> pullNearby(level, player);
            case AEGIS -> shield(player);
            case VITALITY -> restore(player);
        }
        player.displayClientMessage(Component.translatable("message.astralrelics.relic_used"), true);
    }

    private static List<LivingEntity> nearby(Level level, Player player, double radius) {
        return level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(radius),
                entity -> entity != player && entity.isAlive()
        );
    }

    private static void slowNearby(Level level, Player player) {
        for (LivingEntity target : nearby(level, player, 8.0D)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 2));
            target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 120, 1));
        }
        level.broadcastEntityEvent(player, (byte) 15);
    }

    private static void blink(Level level, Player player) {
        Vec3 look = player.getLookAngle();
        double x = player.getX() + look.x * 8.0D;
        double y = player.getY() + Math.max(-2.0D, Math.min(2.0D, look.y * 8.0D));
        double z = player.getZ() + look.z * 8.0D;
        AABB destination = player.getBoundingBox().move(x - player.getX(), y - player.getY(), z - player.getZ());

        if (level.noCollision(player, destination)) {
            player.teleportTo(x, y, z);
            level.addParticle(ParticleTypes.PORTAL, x, y + 0.5D, z, 0.0D, 0.1D, 0.0D);
        }
    }

    private static void igniteNearby(Level level, Player player) {
        for (LivingEntity target : nearby(level, player, 6.0D)) {
            target.setSecondsOnFire(5);
            target.hurt(player.damageSources().playerAttack(player), 5.0F);
        }
    }

    private static void pullNearby(Level level, Player player) {
        for (LivingEntity target : nearby(level, player, 8.0D)) {
            double dx = player.getX() - target.getX();
            double dz = player.getZ() - target.getZ();
            double distance = Math.max(Math.sqrt(dx * dx + dz * dz), 0.1D);
            target.push(dx / distance * 0.8D, 0.25D, dz / distance * 0.8D);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        }
    }

    private static void shield(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1));
    }

    private static void restore(Player player) {
        player.heal(6.0F);
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WITHER);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
    }
}

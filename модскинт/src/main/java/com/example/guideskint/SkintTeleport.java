package com.example.guideskint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SkintTeleport {
    public static final int RADIUS = 2;
    private static final int COOLDOWN_TICKS = 20;
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    private SkintTeleport() {}

    /** Телепорт к конкретной точке (после выбора в GUI). */
    public static void teleportTo(ServerPlayer player, String targetDim, BlockPos targetPos) {
        MinecraftServer server = player.server;
        SkintData data = SkintData.get(server);
        data.prune(server);
        List<SkintData.Entry> list = data.list(player.getUUID());

        // Проверяем, что цель действительно принадлежит игроку
        boolean owned = false;
        for (SkintData.Entry e : list) {
            if (e.dim().equals(targetDim) && e.pos().equals(targetPos)) {
                owned = true;
                break;
            }
        }
        if (!owned) {
            player.displayClientMessage(Component.translatable("message.guideskint.not_yours"), true);
            return;
        }

        // Игрок должен быть рядом с одним из своих скинтов
        String dim = player.level().dimension().location().toString();
        BlockPos pp = player.blockPosition();
        boolean near = false;
        for (SkintData.Entry e : list) {
            if (!e.dim().equals(dim)) continue;
            if (Math.abs(pp.getX() - e.pos().getX()) <= RADIUS
                    && Math.abs(pp.getY() - e.pos().getY()) <= RADIUS
                    && Math.abs(pp.getZ() - e.pos().getZ()) <= RADIUS) {
                near = true;
                break;
            }
        }
        if (!near) {
            player.displayClientMessage(Component.translatable("message.guideskint.not_near"), true);
            return;
        }

        long now = server.overworld().getGameTime();
        Long last = LAST_USE.get(player.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) {
            return;
        }

        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(targetDim));
        ServerLevel target = server.getLevel(key);
        if (target == null) {
            return;
        }

        LAST_USE.put(player.getUUID(), now);
        ServerLevel from = player.serverLevel();
        from.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        from.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(),
                30, 0.3, 0.5, 0.3, 0.1);

        double x = targetPos.getX() + 0.5;
        double y = targetPos.getY() + 1.0;
        double z = targetPos.getZ() + 0.5;
        player.teleportTo(target, x, y, z, player.getYRot(), player.getXRot());
        player.fallDistance = 0;

        target.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        target.sendParticles(ParticleTypes.PORTAL, x, y + 1, z, 30, 0.3, 0.5, 0.3, 0.1);
    }
}

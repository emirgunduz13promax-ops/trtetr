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
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SkintTeleport {
    public static final int RADIUS = 2;
    private static final int COOLDOWN_TICKS = 20;
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    private SkintTeleport() {}

    /** Индекс ближайшего скинта в радиусе RADIUS по всем сторонам, или -1. */
    public static int nearestIndex(ServerPlayer player, List<SkintData.Entry> all) {
        String dim = player.level().dimension().location().toString();
        BlockPos pp = player.blockPosition();
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < all.size(); i++) {
            SkintData.Entry e = all.get(i);
            if (!e.dim().equals(dim)) continue;
            int dx = Math.abs(pp.getX() - e.pos().getX());
            int dy = Math.abs(pp.getY() - e.pos().getY());
            int dz = Math.abs(pp.getZ() - e.pos().getZ());
            if (dx <= RADIUS && dy <= RADIUS && dz <= RADIUS) {
                double d = pp.distSqr(e.pos());
                if (d < bestDist) {
                    bestDist = d;
                    best = i;
                }
            }
        }
        return best;
    }

    /** Отправляет клиенту список всех скинтов, чтобы он открыл окно выбора. */
    public static void sendList(ServerPlayer player) {
        MinecraftServer server = player.server;
        SkintData data = SkintData.get(server);
        data.prune(server);
        List<SkintData.Entry> all = data.all();
        int current = nearestIndex(player, all);
        if (current < 0) {
            player.displayClientMessage(Component.translatable("message.guideskint.not_near"), true);
            return;
        }
        List<NetworkHandler.Info> infos = new ArrayList<>();
        for (SkintData.Entry e : all) {
            infos.add(new NetworkHandler.Info(e.name(), e.dim(), e.pos()));
        }
        NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new NetworkHandler.OpenListPacket(infos, current));
    }

    public static void teleportTo(ServerPlayer player, String targetDim, BlockPos targetPos) {
        MinecraftServer server = player.server;
        SkintData data = SkintData.get(server);
        data.prune(server);
        List<SkintData.Entry> all = data.all();

        int current = nearestIndex(player, all);
        if (current < 0) {
            player.displayClientMessage(Component.translatable("message.guideskint.not_near"), true);
            return;
        }
        int target = data.indexOf(targetDim, targetPos);
        if (target < 0 || target == current) {
            return;
        }

        long now = server.overworld().getGameTime();
        Long last = LAST_USE.get(player.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) {
            return;
        }

        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(targetDim));
        ServerLevel level = server.getLevel(key);
        if (level == null) {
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
        player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
        player.fallDistance = 0;

        level.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.PORTAL, x, y + 1, z, 30, 0.3, 0.5, 0.3, 0.1);
    }
}

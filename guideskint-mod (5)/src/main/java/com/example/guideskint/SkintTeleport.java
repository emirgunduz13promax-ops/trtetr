package com.example.guideskint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = GuideSkintMod.MODID)
public final class SkintTeleport {
    public static final int RADIUS = 2;
    /** Через сколько тиков после начала затемнения происходит сам телепорт. */
    private static final int FADE_OUT_TICKS = 7;
    private static final DustParticleOptions YELLOW = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.1F), 1.2F);

    private record Pending(long executeAt, String dim, BlockPos pos) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private SkintTeleport() {}

    public static boolean isSeated(ServerPlayer p) {
        return p.getVehicle() instanceof SeatEntity;
    }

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

    private static Direction facing(BlockState st) {
        return st.hasProperty(GuideSkintBlock.FACING) ? st.getValue(GuideSkintBlock.FACING) : Direction.NORTH;
    }

    /** Сажает игрока на невидимое сиденье рядом со скинтом (перед ним). */
    private static void seatPlayer(ServerPlayer p, ServerLevel level, BlockPos pos, boolean teleport) {
        Direction f = facing(level.getBlockState(pos));
        double x = pos.getX() + 0.5 + f.getStepX() * 1.1;
        double y = pos.getY();
        double z = pos.getZ() + 0.5 + f.getStepZ() * 1.1;
        float yaw = f.getOpposite().toYRot(); // смотрим на скинт

        if (teleport) {
            if (p.isPassenger()) p.stopRiding();
            burst(p.serverLevel(), p.getX(), p.getY(), p.getZ());
            p.teleportTo(level, x, y, z, yaw, p.getXRot());
            p.fallDistance = 0;
        }
        SeatEntity seat = GuideSkintMod.SEAT.get().create(level);
        if (seat == null) return;
        seat.setPos(x, y, z);
        level.addFreshEntity(seat);
        p.startRiding(seat, true);
        if (teleport) burst(level, x, y, z);
    }

    private static void burst(ServerLevel level, double x, double y, double z) {
        level.sendParticles(YELLOW, x, y + 1.0, z, 25, 0.3, 0.5, 0.3, 0.02);
    }

    /** Игрок нажал B рядом со скинтом: садимся. */
    public static void sit(ServerPlayer p) {
        if (p.isPassenger()) return;
        SkintData data = SkintData.get(p.server);
        data.prune(p.server);
        List<SkintData.Entry> all = data.all();
        int idx = nearestIndex(p, all);
        if (idx < 0) {
            p.displayClientMessage(Component.translatable("message.guideskint.not_near"), true);
            return;
        }
        seatPlayer(p, p.serverLevel(), all.get(idx).pos(), false);
    }

    /** Отправляет клиенту список всех скинтов, чтобы он открыл окно выбора. */
    public static void sendList(ServerPlayer player) {
        if (!isSeated(player)) return;
        MinecraftServer server = player.server;
        SkintData data = SkintData.get(server);
        data.prune(server);
        List<SkintData.Entry> all = data.all();
        int current = nearestIndex(player, all);
        if (current < 0) return;
        List<NetworkHandler.Info> infos = new ArrayList<>();
        for (SkintData.Entry e : all) {
            infos.add(new NetworkHandler.Info(e.name(), e.dim(), e.pos()));
        }
        NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new NetworkHandler.OpenListPacket(infos, current));
    }

    /** Запрос телепорта: сначала затемнение, сам телепорт чуть позже (в onServerTick). */
    public static void teleportTo(ServerPlayer player, String targetDim, BlockPos targetPos) {
        MinecraftServer server = player.server;
        if (!isSeated(player) || PENDING.containsKey(player.getUUID())) return;

        SkintData data = SkintData.get(server);
        data.prune(server);
        List<SkintData.Entry> all = data.all();
        int current = nearestIndex(player, all);
        int target = data.indexOf(targetDim, targetPos);
        if (current < 0 || target < 0 || target == current) return;

        PENDING.put(player.getUUID(), new Pending(server.getTickCount() + FADE_OUT_TICKS, targetDim, targetPos));
        NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new NetworkHandler.FadePacket(true));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> en = it.next();
            Pending pend = en.getValue();
            if (server.getTickCount() < pend.executeAt()) continue;
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(en.getKey());
            if (player == null) continue;

            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(pend.dim()));
            ServerLevel level = server.getLevel(key);
            if (level != null && level.getBlockState(pend.pos()).is(GuideSkintMod.GUIDE_SKINT.get())) {
                seatPlayer(player, level, pend.pos(), true);
            }
            NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new NetworkHandler.FadePacket(false));
        }
    }
}

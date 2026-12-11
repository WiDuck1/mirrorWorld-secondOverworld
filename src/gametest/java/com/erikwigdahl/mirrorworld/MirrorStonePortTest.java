package com.erikwigdahl.mirrorworld;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class MirrorStonePortTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            var server = world.getServer();
            context.waitTicks(40);
            Vec3 departure = server.computeOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                var destination = game.getLevel(MirrorWorld.RESOURCE_WORLD);
                check(destination != null, "Mirror World dimension did not load");
                // A known safe landing surface keeps the test independent of terrain and fluids.
                BlockPos floor = new BlockPos(player.getBlockX(), 300, player.getBlockZ());
                destination.getChunkAt(floor);
                for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-2, 0, -2), floor.offset(2, 0, 2))) {
                    destination.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MirrorWorld.MIRROR_STONE));
                MirrorWorld.MIRROR_STONE.use(player.level(), player, InteractionHand.MAIN_HAND);
                return player.position();
            });

            context.waitFor(client -> ((AttachmentTarget) client.player)
                    .getAttachedOrElse(MirrorWorld.MIRROR_CHARGING, false));
            context.waitTicks(5);
            context.runOnClient(client -> check(client.player.portalProcess != null,
                    "Charging did not activate the client portal effect"));
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                player.teleportTo(player.getX() + 1, player.getY(), player.getZ());
            });
            context.waitFor(client -> !((AttachmentTarget) client.player)
                    .getAttachedOrElse(MirrorWorld.MIRROR_CHARGING, false));
            context.waitTicks(15);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                check(player.level().dimension().equals(Level.OVERWORLD), "Movement did not cancel travel");
                player.teleportTo(departure.x, departure.y, departure.z);
            });
            context.waitTicks(10);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                MirrorWorld.MIRROR_STONE.use(player.level(), player, InteractionHand.MAIN_HAND);
            });
            context.waitFor(client -> client.level.dimension().equals(MirrorWorld.RESOURCE_WORLD), 300);
            context.waitTicks(45);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                check(((AttachmentTarget) player).getAttachedOrCreate(MirrorWorld.TRAVEL_POSITIONS)
                        .contains("overworld"), "Overworld return position was not saved");
                MirrorWorld.MIRROR_STONE.use(player.level(), player, InteractionHand.MAIN_HAND);
            });
            context.waitFor(client -> client.level.dimension().equals(Level.OVERWORLD), 300);
            server.runOnServer(game -> {
                var player = game.getPlayerList().getPlayers().getFirst();
                check(player.position().distanceToSqr(departure) < 0.01, "Return position was not restored");
                check(((AttachmentTarget) player).getAttachedOrCreate(MirrorWorld.TRAVEL_POSITIONS)
                        .contains("resource_world"), "Mirror World return position was not saved");
            });
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

package com.erikwigdahl.mirrorworld.gametest;

import com.erikwigdahl.mirrorworld.MirrorWorld;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(MirrorStonePortTests.MOD_ID)
public class MirrorStonePortTests {
    public static final String MOD_ID = "mirrorworld_test";
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, MOD_ID);
    static {
        FUNCTIONS.register("travel", () -> MirrorStonePortTests::travel);
    }

    public MirrorStonePortTests(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(MirrorStonePortTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "travel");
        var environment = event.registerEnvironment(id);
        event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id),
                new TestData<>(environment, net.minecraft.resources.Identifier.withDefaultNamespace("empty"), 400, 0, true)));
    }

    private static void travel(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var destination = server.getLevel(MirrorWorld.RESOURCE_WORLD);
        helper.assertTrue(destination != null, "Mirror World did not load");
        var profile = new GameProfile(UUID.randomUUID(), "MirrorPortTest");
        var player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
        player.setNoGravity(true);
        Vec3 departure = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        level.setBlockAndUpdate(BlockPos.containing(departure).below(), Blocks.STONE.defaultBlockState());
        player.teleportTo(departure.x, departure.y, departure.z);
        player.setYRot(37);
        player.setXRot(12);
        // A controlled landing platform makes travel independent of ocean/terrain placement.
        BlockPos floor = new BlockPos(player.getBlockX(), 300, player.getBlockZ());
        destination.getChunkAt(floor);
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-2, 0, -2), floor.offset(2, 0, 2))) {
            destination.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        ItemStack stone = new ItemStack(MirrorWorld.MIRROR_STONE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stone);
        use(player);
        helper.assertTrue(player.getData(MirrorWorld.MIRROR_CHARGING), "Charge did not start");
        helper.startSequence()
                .thenExecuteAfter(5, () -> player.teleportTo(departure.x + 1, departure.y, departure.z))
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(player.getData(MirrorWorld.MIRROR_CHARGING), "Movement did not cancel charging");
                    helper.assertTrue(player.level().dimension().equals(Level.OVERWORLD), "Cancelled charge teleported");
                    player.teleportTo(departure.x, departure.y, departure.z);
                })
                .thenExecuteAfter(15, () -> use(player))
                .thenExecuteAfter(85, () -> {
                    helper.assertTrue(player.level().dimension().equals(MirrorWorld.RESOURCE_WORLD), "Outbound travel failed");
                    helper.assertTrue(player.getData(MirrorWorld.TRAVEL_POSITIONS).contains("overworld"), "Return position was not saved");
                    helper.assertFalse(player.getData(MirrorWorld.MIRROR_CHARGING), "Charge was not cleared after travel");
                })
                .thenExecuteAfter(40, () -> use(player))
                .thenExecuteAfter(85, () -> {
                    helper.assertTrue(player.level().dimension().equals(Level.OVERWORLD), "Return travel failed");
                    helper.assertTrue(player.position().distanceToSqr(departure) < 0.01, "Return position was not restored");
                    helper.assertTrue(Math.abs(player.getYRot() - 37) < 0.01 && Math.abs(player.getXRot() - 12) < 0.01,
                            "Return viewing direction was not restored");
                    helper.assertTrue(player.getData(MirrorWorld.TRAVEL_POSITIONS).contains("resource_world"), "Mirror World position was not saved");
                    helper.assertTrue(stone.getCount() == 1, "Travel consumed the stone");
                    server.getPlayerList().remove(player);
                })
                .thenSucceed();
    }

    private static void use(ServerPlayer player) {
        MirrorWorld.MIRROR_STONE.get().use(player.level(), player, InteractionHand.MAIN_HAND);
    }
}

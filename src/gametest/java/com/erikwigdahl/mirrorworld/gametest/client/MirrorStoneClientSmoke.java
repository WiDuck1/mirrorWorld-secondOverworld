package com.erikwigdahl.mirrorworld.gametest.client;

import com.erikwigdahl.mirrorworld.gametest.MirrorStonePortTests;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.LoggerFactory;

@Mod(value = MirrorStonePortTests.MOD_ID, dist = Dist.CLIENT)
public class MirrorStoneClientSmoke {
    private int ticks;

    public MirrorStoneClientSmoke() {
        if (Boolean.getBoolean("mirrorworld.clientSmokeTest")) {
            NeoForge.EVENT_BUS.addListener(this::tick);
        }
    }

    private void tick(ClientTickEvent.Post event) {
        // Client ticks start after the initial resource reload has finished.
        if (++ticks == 20) {
            // Force transformation of the portal mixin's target, even at the title screen.
            LocalPlayer.class.getDeclaredMethods();
            LoggerFactory.getLogger("mirrorworld_test").info("Client startup, resource loading, and portal mixin smoke test passed");
            Minecraft.getInstance().stop();
        }
    }
}

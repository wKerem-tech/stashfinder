package io.github.wkeremtech.stashfinder.test;

import io.github.wkeremtech.stashfinder.Stash;
import io.github.wkeremtech.stashfinder.Stashfinder;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;

public final class PlayTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        // The test machine has no graphics card: draw little until the world is there, or nothing is left to make it.
        context.runOnClient(mc -> {
            mc.options.menuBackgroundBlurriness().set(0);
            mc.options.framerateLimit().set(10);
            mc.options.renderDistance().set(5);
            mc.options.simulationDistance().set(5);
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.runOnClient(mc -> {
                mc.options.menuBackgroundBlurriness().set(5);
                mc.options.framerateLimit().set(60);
            });
            world.getClientWorld().waitForChunksRender();
            BlockPos p = context.computeOnClient(mc -> mc.player.blockPosition());
            String at = (p.getX()) + " " + (p.getY()) + " " + (p.getZ() + 2);
            String second = (p.getX() + 1) + " " + (p.getY()) + " " + (p.getZ() + 2);
            var server = world.getServer();
            server.runCommand("setblock " + at + " chest[facing=north,type=left]");
            server.runCommand("setblock " + second + " chest[facing=north,type=right]");
            server.runCommand("item replace block " + at + " container.0 with diamond 12");
            server.runCommand("item replace block " + at + " container.1 with enchanted_book[stored_enchantments={\"minecraft:mending\":1}]");
            server.runCommand("item replace block " + at + " container.2 with blue_shulker_box[container=[{slot:0,item:{id:\"minecraft:ender_pearl\",count:16}}]]");
            server.runCommand("item replace block " + second + " container.3 with diamond 5");
            server.runCommand("tp @p " + (p.getX() + 0.5) + " " + p.getY() + " " + (p.getZ() + 0.5) + " 0 45");
            context.waitTicks(20);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitFor(mc -> mc.screen instanceof AbstractContainerScreen);
            context.waitTicks(10);
            context.runOnClient(mc -> mc.player.closeContainer());
            context.waitTicks(5);
            check(context.computeOnClient(mc -> Stashfinder.here().size()) == 1, "a large chest is one stash");
            check(count(context, "diamond") == 17, "both halves are counted");
            check(count(context, "mending") == 1, "enchantments can be searched");
            check(count(context, "pearl") == 16, "shulker boxes are searched too");

            server.runCommand("tp @p " + (p.getX() - 9.5) + " " + p.getY() + " " + (p.getZ() - 6.5) + " -40 10");
            context.waitTicks(20);
            context.getInput().pressKey(Stashfinder.open);
            context.waitTicks(5);
            context.takeScreenshot("all");
            context.getInput().typeChars("mend");
            context.waitTicks(5);
            context.takeScreenshot("search");
            context.getInput().setCursorPos(context.computeOnClient(mc -> mc.getWindow().getScreenWidth() / 2.0), 125);
            context.getInput().pressMouse(0);
            context.waitTicks(40);
            check(context.computeOnClient(mc -> mc.screen == null && Stashfinder.target() != null), "clicking a result leads there");
            context.takeScreenshot("arrow");

            server.runCommand("fill " + at + " " + second + " air");
            context.waitTicks(45);
            check(context.computeOnClient(mc -> Stashfinder.here().isEmpty()), "a broken chest is forgotten");
            check(context.computeOnClient(mc -> Stashfinder.target() == null), "and so is the arrow");
        }
    }

    private static int count(ClientGameTestContext context, String query) {
        return context.computeOnClient(mc -> {
            int count = 0;
            for (Stash stash : Stashfinder.here()) for (Stash.Item item : stash.items) if (item.matches(query)) count += item.count;
            return count;
        });
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Failed: " + what);
        System.out.println("PLAYTEST ok: " + what);
    }
}

package io.github.wkeremtech.stashfinder;

import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.lwjgl.glfw.GLFW;

public final class Stashfinder implements ClientModInitializer {
    public static final String ID = "stashfinder";
    /** A click older than this did not open the screen we see. */
    private static final int CLICK_LIFE = 100;
    private static final Type TYPE = new TypeToken<Map<String, List<Stash>>>() { }.getType();

    public static KeyMapping open;
    private static Map<String, List<Stash>> all = new HashMap<>();
    private static Stash clicked;
    private static int clickAge;
    private static Stash watching;
    private static int watchedMenu = -1;
    private static Stash target;
    private static String targetLabel = "";
    private static int ticks;

    @Override
    public void onInitializeClient() {
        all = Store.load(Places.config("stashes.json"), TYPE, HashMap::new);
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        open = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.stashfinder.open", GLFW.GLFW_KEY_K, category));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() && !player.isSpectator()) click(level, hit.getBlockPos());
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Stashfinder::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            save();
            target = null;
            clicked = null;
            watching = null;
        }));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "arrow"), Stashfinder::draw);
    }

    public static List<Stash> here() {
        return all.computeIfAbsent(Places.world(), k -> new ArrayList<>());
    }

    public static void save() {
        all.values().removeIf(List::isEmpty);
        Store.save(Places.config("stashes.json"), all);
    }

    public static void follow(Stash stash, String label) {
        target = stash;
        targetLabel = label;
    }

    public static Stash target() {
        return target;
    }

    private static void click(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        clicked = null;
        clickAge = 0;
        Stash stash = new Stash();
        stash.block = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (state.getBlock() instanceof EnderChestBlock) {
            clicked = stash;
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof Container)) return;
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            // Both halves of a large chest are one stash.
            BlockPos other = ChestBlock.getConnectedBlockPos(pos, state);
            if (other.compareTo(pos) < 0) pos = other;
        }
        stash.dimension = level.dimension().identifier().toString();
        stash.x = pos.getX();
        stash.y = pos.getY();
        stash.z = pos.getZ();
        clicked = stash;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        while (open.consumeClick()) mc.setScreen(new SearchScreen(mc.screen));
        ticks++;
        if (clicked != null && ++clickAge > CLICK_LIFE) clicked = null;

        if (mc.screen instanceof AbstractContainerScreen<?> screen && storage(screen.getMenu())) {
            AbstractContainerMenu menu = screen.getMenu();
            if (menu.containerId != watchedMenu) {
                watchedMenu = menu.containerId;
                watching = clicked;
                clicked = null;
                if (watching != null && target != null && target.isAt(watching.dimension, watching.x, watching.y, watching.z)) {
                    target = null;
                }
            }
            if (watching != null) read(menu, watching);
        } else if (watching != null) {
            remember(watching);
            watching = null;
            watchedMenu = -1;
        } else {
            watchedMenu = -1;
        }
        if (ticks % 20 == 0) forgetBroken(mc);
        if (ticks % 6 == 0) sparkle(mc);
    }

    private static boolean storage(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof HopperMenu || menu instanceof DispenserMenu;
    }

    private static void read(AbstractContainerMenu menu, Stash stash) {
        stash.items.clear();
        for (Slot slot : menu.slots) {
            if (!(slot.container instanceof Inventory)) read(slot.getItem(), stash, "");
        }
    }

    private static void read(ItemStack stack, Stash stash, String inside) {
        if (stack.isEmpty()) return;
        String name = stack.getHoverName().getString();
        String extra = enchantments(stack);
        if (!inside.isEmpty()) extra = extra.isEmpty() ? inside : extra + " · " + inside;
        stash.add(new Stash.Item(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), name, extra, stack.getCount()));
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        // One level is enough: the game does not allow a shulker box inside another one.
        if (contents != null && inside.isEmpty()) {
            for (ItemStack inner : contents.nonEmptyItems()) read(inner, stash, "▣ " + name);
        }
    }

    private static String enchantments(ItemStack stack) {
        StringBuilder out = new StringBuilder();
        for (var type : List.of(DataComponents.ENCHANTMENTS, DataComponents.STORED_ENCHANTMENTS)) {
            ItemEnchantments list = stack.get(type);
            if (list == null) continue;
            for (var entry : list.entrySet()) {
                if (!out.isEmpty()) out.append(", ");
                out.append(Enchantment.getFullname(entry.getKey(), entry.getIntValue()).getString());
            }
        }
        return out.toString();
    }

    private static void remember(Stash stash) {
        stash.seen = System.currentTimeMillis();
        List<Stash> list = here();
        list.removeIf(old -> old.isAt(stash.dimension, stash.x, stash.y, stash.z));
        if (!stash.items.isEmpty()) list.add(stash);
        save();
    }

    /** Forgets a stash once the player can see that the block is no longer there. */
    private static void forgetBroken(Minecraft mc) {
        String dimension = Places.dimension();
        boolean changed = here().removeIf(stash -> {
            if (!stash.dimension.equals(dimension)) return false;
            if (stash.distance(mc.player.getX(), mc.player.getY(), mc.player.getZ()) > 32) return false;
            BlockPos pos = new BlockPos(stash.x, stash.y, stash.z);
            boolean gone = mc.level.isLoaded(pos) && !(mc.level.getBlockEntity(pos) instanceof Container);
            if (gone && stash == target) target = null;
            return gone;
        });
        if (changed) save();
    }

    private static void sparkle(Minecraft mc) {
        if (target == null || target.everywhere() || !target.dimension.equals(Places.dimension()) || mc.isPaused()) return;
        if (target.distance(mc.player.getX(), mc.player.getY(), mc.player.getZ()) > 24) return;
        var random = mc.level.getRandom();
        mc.level.addParticle(ParticleTypes.END_ROD, target.x + random.nextDouble(), target.y + 1.05,
                target.z + random.nextDouble(), 0, 0.03, 0);
    }

    static String dimensionName(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.substring(id.indexOf(':') + 1).split("[_/]")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    private static void draw(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || mc.player == null || mc.options.hideGui) return;
        Component where;
        if (target.everywhere()) {
            where = Component.translatable("stashfinder.ender");
        } else if (target.dimension.equals(Places.dimension())) {
            double distance = target.distance(mc.player.getX(), mc.player.getY(), mc.player.getZ());
            where = Component.literal(Compass.arrow(target.x + 0.5 - mc.player.getX(), target.z + 0.5 - mc.player.getZ(), mc.player.getYRot())
                    + " " + Math.round(distance) + " m  ·  " + target.x + " " + target.y + " " + target.z);
        } else {
            where = Component.translatable("stashfinder.other", dimensionName(target.dimension));
        }
        int width = Math.max(mc.font.width(where), mc.font.width(targetLabel)) + 12;
        int x = (g.guiWidth() - width) / 2;
        int y = g.guiHeight() - 84;
        g.fill(x, y, x + width, y + 24, 0x90101418);
        g.drawCenteredString(mc.font, targetLabel, g.guiWidth() / 2, y + 3, 0xFFF2D675);
        g.drawCenteredString(mc.font, where, g.guiWidth() / 2, y + 13, 0xFFFFFFFF);
    }
}

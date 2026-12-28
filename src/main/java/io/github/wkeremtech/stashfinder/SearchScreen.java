package io.github.wkeremtech.stashfinder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class SearchScreen extends ListScreen {
    private static final int LIMIT = 200;

    /** The same item in all the places it was seen. */
    private static final class Hit {
        private final Stash.Item item;
        private int total;
        private int places;
        private Stash nearest;
        private double distance = Double.MAX_VALUE;

        private Hit(Stash.Item item) {
            this.item = item;
        }
    }

    public SearchScreen(Screen parent) {
        super(Component.translatable("stashfinder.title"), parent, true);
    }

    @Override
    protected Component emptyText() {
        return Component.translatable("stashfinder.empty");
    }

    @Override
    protected List<Row> rows(String query) {
        Map<String, Hit> hits = new LinkedHashMap<>();
        String dimension = Places.dimension();
        for (Stash stash : Stashfinder.here()) {
            // Another dimension is always further away than anything in this one.
            double distance = stash.everywhere() ? 1.0e8 : stash.dimension.equals(dimension)
                    ? stash.distance(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ()) : 1.0e9;
            for (Stash.Item item : stash.items) {
                if (!query.isEmpty() && !item.matches(query)) continue;
                Hit hit = hits.computeIfAbsent(item.key(), k -> new Hit(item));
                hit.total += item.count;
                hit.places++;
                if (distance < hit.distance) {
                    hit.distance = distance;
                    hit.nearest = stash;
                }
            }
        }
        List<Row> rows = new ArrayList<>();
        hits.values().stream().sorted(Comparator.comparingInt((Hit h) -> -h.total)).limit(LIMIT).forEach(hit -> rows.add(row(hit)));
        return rows;
    }

    private Row row(Hit hit) {
        ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(hit.item.id)));
        String label = hit.item.name + " × " + hit.total;
        MutableComponent detail = Component.empty();
        if (!hit.item.extra.isEmpty()) detail.append(hit.item.extra + "  ·  ");
        detail.append(hit.places == 1 ? Component.translatable("stashfinder.place") : Component.translatable("stashfinder.places", hit.places));
        detail.append("  ·  ");
        if (hit.nearest.everywhere()) detail.append(Component.translatable("stashfinder.ender"));
        else if (hit.distance >= 1.0e9) detail.append(Component.translatable("stashfinder.other", Stashfinder.dimensionName(hit.nearest.dimension)));
        else detail.append(Component.translatable("stashfinder.nearest", Math.round(hit.distance)));
        return new Row(icon, Component.literal(label), detail, () -> {
            Stashfinder.follow(hit.nearest, hit.item.name);
            minecraft.setScreen(null);
        }, null);
    }

    @Override
    protected List<Button> footer() {
        Button clear = Button.builder(Component.translatable("stashfinder.stop"), b -> {
            Stashfinder.follow(null, "");
            b.active = false;
        }).build();
        clear.active = Stashfinder.target() != null;
        return List.of(clear);
    }
}

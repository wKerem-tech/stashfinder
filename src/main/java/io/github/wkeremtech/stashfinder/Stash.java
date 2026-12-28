package io.github.wkeremtech.stashfinder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What was last seen in one container. */
public final class Stash {
    /** Items that look the same are one entry. {@code extra} holds enchantments or the box the item is in. */
    public static final class Item {
        public String id = "";
        public String name = "";
        public String extra = "";
        public int count;

        public Item() {
        }

        public Item(String id, String name, String extra, int count) {
            this.id = id;
            this.name = name;
            this.extra = extra;
            this.count = count;
        }

        String key() {
            return id + "\n" + name + "\n" + extra;
        }

        /** Every word of the query has to appear somewhere. */
        public boolean matches(String query) {
            String text = (name + " " + extra + " " + id.replace('_', ' ')).toLowerCase(Locale.ROOT);
            for (String word : query.split("\\s+")) if (!text.contains(word)) return false;
            return true;
        }
    }

    public String dimension = "";
    public int x;
    public int y;
    public int z;
    public String block = "";
    public long seen;
    public List<Item> items = new ArrayList<>();

    /** An ender chest has the same content everywhere. */
    public boolean everywhere() {
        return dimension.isEmpty();
    }

    public boolean isAt(String dimension, int x, int y, int z) {
        return this.dimension.equals(dimension) && this.x == x && this.y == y && this.z == z;
    }

    public void add(Item item) {
        for (Item old : items) {
            if (old.key().equals(item.key())) {
                old.count += item.count;
                return;
            }
        }
        items.add(item);
    }

    public double distance(double px, double py, double pz) {
        double dx = x + 0.5 - px;
        double dy = y + 0.5 - py;
        double dz = z + 0.5 - pz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}

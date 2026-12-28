package io.github.wkeremtech.stashfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StashTest {
    @Test
    void searchesNameEnchantmentAndId() {
        Stash.Item book = new Stash.Item("minecraft:enchanted_book", "Enchanted Book", "Mending", 1);
        assertTrue(book.matches("mending"));
        assertTrue(book.matches("book mend"));
        assertTrue(book.matches("enchanted book"));
        assertFalse(book.matches("mending sword"));
    }

    @Test
    void sameItemsAreCountedTogether() {
        Stash stash = new Stash();
        stash.add(new Stash.Item("a:b", "B", "", 64));
        stash.add(new Stash.Item("a:b", "B", "", 3));
        stash.add(new Stash.Item("a:b", "Renamed", "", 1));
        assertEquals(2, stash.items.size());
        assertEquals(67, stash.items.getFirst().count);
    }

    @Test
    void arrowPointsTheRightWay() {
        assertEquals("↑", Compass.arrow(0, 10, 0));
        assertEquals("→", Compass.arrow(-10, 0, 0));
        assertEquals("←", Compass.arrow(10, 0, 0));
        assertEquals("↓", Compass.arrow(0, 10, 180));
    }
}

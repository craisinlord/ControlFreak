package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WheelsTest {
    @Test
    void pickStartsAtTopAndGoesClockwise() {
        assertEquals(0, Wheels.pick(0, -10, 4, 2));
        assertEquals(1, Wheels.pick(10, 0, 4, 2));
        assertEquals(2, Wheels.pick(0, 10, 4, 2));
        assertEquals(3, Wheels.pick(-10, 0, 4, 2));
        assertEquals(0, Wheels.pick(-3, -10, 4, 2));
        assertEquals(-1, Wheels.pick(1, 1, 4, 2));
        assertEquals(-1, Wheels.pick(10, 0, 0, 2));
        for (int n = 1; n <= Wheels.NOTCHES; n++) {
            for (int i = 0; i < n; i++) {
                double a = Wheels.angle(i, n);
                assertEquals(i, Wheels.pick(Math.sin(a) * 50, -Math.cos(a) * 50, n, 5), "notch " + i + " of " + n);
            }
        }
    }

    @Test
    void slotsAndIds() {
        assertEquals(3, Wheels.slotOf(Wheels.openId(3)));
        assertEquals(3, Wheels.slotOf(Wheels.fireId(3)));
        assertTrue(Wheels.isFire(Wheels.fireId(3)));
        assertFalse(Wheels.isFire(Wheels.openId(3)));
        assertEquals(-1, Wheels.slotOf("key.control_freak.open"));
        assertEquals(-1, Wheels.slotOf(Wheels.PREFIX + "99"));
        assertEquals(-1, Wheels.slotOf("key.jei.bookmark"));
    }

    @Test
    void createFillsSlotsInOrderAndStops() {
        Wheels w = new Wheels();
        for (int i = 1; i <= Wheels.SLOTS; i++) {
            Wheels.Wheel made = w.create("Wheel");
            assertNotNull(made);
            assertEquals(i, made.slot);
        }
        assertNull(w.create("Wheel"));
        assertEquals("Wheel 2", w.find(2).name);
        w.delete(3);
        assertEquals(3, w.create("X").slot);
        assertEquals(3, w.list.get(2).slot);
    }

    @Test
    void notchLimits() {
        Wheels.Wheel w = new Wheels().create("W");
        assertEquals(1, w.pages.size());
        assertEquals(Wheels.START_NOTCHES, w.page(0).size());
        while (w.addNotch(0)) {
        }
        assertEquals(Wheels.NOTCHES, w.page(0).size());
        while (w.removeNotch(0, 0)) {
        }
        assertEquals(1, w.page(0).size());
        while (w.addPage()) {
        }
        assertEquals(Wheels.PAGES, w.pages.size());
        while (w.removePage(0)) {
        }
        assertEquals(1, w.pages.size());
    }

    @Test
    void moveWrapsAround() {
        Wheels.Wheel w = new Wheels().create("W");
        w.page(0).get(0).name = "a";
        assertEquals(Wheels.START_NOTCHES - 1, w.moveNotch(0, 0, -1));
        assertEquals("a", w.page(0).get(Wheels.START_NOTCHES - 1).name);
        assertEquals(0, w.moveNotch(0, Wheels.START_NOTCHES - 1, 1));
        assertEquals("a", w.page(0).get(0).name);
    }

    @Test
    void mergeSkipsSameNameAndFindsFreeSlots() {
        Wheels mine = new Wheels();
        mine.create("Powers");
        Wheels pack = new Wheels();
        pack.create("Powers");
        Wheels.Wheel tools = pack.create("Tools");
        tools.page(0).get(0).binds.add("key.a");
        List<Wheels.Wheel> added = mine.merge(pack.list);
        assertEquals(1, added.size());
        assertEquals("Tools", added.get(0).name);
        assertEquals(2, added.get(0).slot);
        tools.page(0).get(0).binds.clear();
        assertEquals(List.of("key.a"), mine.named("Tools").page(0).get(0).binds);
    }

    @Test
    void fixRepairsBadFiles() {
        Wheels.Wheel w = new Wheels.Wheel(1, "W");
        w.fix();
        assertEquals(1, w.pages.size());
        for (int i = 0; i < 20; i++) {
            w.pages.get(0).add(new Wheels.Notch());
        }
        w.fix();
        assertEquals(Wheels.NOTCHES, w.page(0).size());
    }
}

package com.craisinlord.controlfreak.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TapHoldsTest {
    @Test
    void decide() {
        assertEquals(TapHolds.Result.TAP, TapHolds.decide(0, 100, false, 250));
        assertEquals(TapHolds.Result.WAIT, TapHolds.decide(0, 200, true, 250));
        assertEquals(TapHolds.Result.HOLD, TapHolds.decide(0, 250, true, 250));
        assertEquals(TapHolds.Result.HOLD, TapHolds.decide(0, 300, false, 250));
    }

    @Test
    void slotsAndIds() {
        assertEquals(7, TapHolds.slotOf(TapHolds.id(7)));
        assertEquals(-1, TapHolds.slotOf(TapHolds.PREFIX + "17"));
        assertEquals(-1, TapHolds.slotOf(Wheels.openId(1)));
        assertEquals(-1, Wheels.slotOf(TapHolds.id(1)));
    }

    @Test
    void createFillsSlotsAndNamesStayUnique() {
        TapHolds t = new TapHolds();
        for (int i = 0; i < TapHolds.SLOTS; i++) {
            assertNotNull(t.create("Key"));
        }
        assertNull(t.create("Key"));
        assertEquals("Key 2", t.list.get(1).name);
        t.delete(5);
        TapHolds.Key k = t.create("Again");
        assertEquals(5, k.slot);
        assertEquals(5, t.list.get(4).slot);
    }

    @Test
    void fixDropsPressOnlyBindsFromTheTapSide() {
        TapHolds.Key k = new TapHolds.Key(1, "k");
        k.tap.addAll(List.of("key.attack", "key.advancements", "key.advancements"));
        k.hold.add("key.attack");
        k.fix();
        assertEquals(List.of("key.advancements"), k.tap);
        assertEquals(List.of("key.attack"), k.hold);
    }

    @Test
    void holdTime() {
        TapHolds.Key k = new TapHolds.Key(1, "k");
        assertEquals(250, k.holdMs(250));
        k.holdMs = 400;
        assertEquals(400, k.holdMs(250));
        assertEquals(300, TapHolds.nextTime(250));
        assertEquals(TapHolds.TIMES[0], TapHolds.nextTime(750));
    }

    @Test
    void mergeByName() {
        TapHolds mine = new TapHolds();
        mine.create("Helmet");
        TapHolds pack = new TapHolds();
        pack.create("Helmet");
        pack.create("Other");
        List<TapHolds.Key> added = mine.merge(pack.list);
        assertEquals(1, added.size());
        assertEquals("Other", added.get(0).name);
        assertTrue(mine.named("Other").slot != mine.named("Helmet").slot);
        assertFalse(mine.list.isEmpty());
    }
}

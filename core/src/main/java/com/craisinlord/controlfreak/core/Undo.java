package com.craisinlord.controlfreak.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class Undo {
    public record Change(String id, Combo before, Combo after, String profile) {
    }

    private final Deque<List<Change>> steps = new ArrayDeque<>();

    public void push(List<Change> changes) {
        if (!changes.isEmpty()) {
            this.steps.push(new ArrayList<>(changes));
            while (this.steps.size() > 100) {
                this.steps.removeLast();
            }
        }
    }

    public List<Change> pop() {
        return this.steps.isEmpty() ? List.of() : this.steps.pop();
    }

    // undo steps name their profile, so a rename has to follow into them
    public void renameProfile(String from, String to) {
        for (List<Change> step : this.steps) {
            step.replaceAll(c -> c.profile().equals(from) ? new Change(c.id(), c.before(), c.after(), to) : c);
        }
    }

    public boolean isEmpty() {
        return this.steps.isEmpty();
    }

    public void clear() {
        this.steps.clear();
    }
}

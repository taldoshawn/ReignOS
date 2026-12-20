package org.reignos.monitor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Device-local opt-out rules. There are only two states, deny by default and
 * explicitly block. Removing a rule never produces a grant. No kernel hooks.
 */
final class RootPolicy {
    static final int LIMIT = 30;
    static final long TIMEOUT_MS = 60_000;
    private final Set<String> blocks;
    private final List<String> events;

    RootPolicy(Set<String> saved, String history) {
        blocks = new HashSet<>(saved);
        events = new ArrayList<>();
        for (String event : history.split("\n", LIMIT + 1)) {
            if (events.size() == LIMIT) break;
            if (event.matches("[0-9]{1,18} [+-] [a-zA-Z0-9_.]+")) events.add(event);
        }
    }

    Set<String> blocked() { return Collections.unmodifiableSet(blocks); }
    List<String> history() { return Collections.unmodifiableList(events); }

    static final class Change {
        final String pkg;
        final boolean block;
        private final long started;
        private boolean consumed;
        Change(String pkg, boolean block, long now) {
            if (pkg == null || !pkg.matches("[a-zA-Z0-9_.]+"))
                throw new IllegalArgumentException("Invalid Android package");
            this.pkg = pkg;
            this.block = block;
            started = now;
        }
    }

    boolean apply(Change change, boolean authenticated, boolean owner, boolean secure,
            long elapsed, long unixMillis) {
        if (change == null || change.consumed) return false;
        change.consumed = true;
        if (!authenticated || !owner || !secure || change.started < 0
                || elapsed < change.started || elapsed - change.started >= TIMEOUT_MS
                || change.block == blocks.contains(change.pkg)) return false;
        if (change.block) blocks.add(change.pkg);
        else blocks.remove(change.pkg);
        events.add(0, unixMillis + (change.block ? " + " : " - ") + change.pkg);
        if (events.size() > LIMIT) events.remove(LIMIT);
        return true;
    }
}

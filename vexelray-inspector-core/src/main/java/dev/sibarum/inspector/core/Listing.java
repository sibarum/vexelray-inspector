package dev.sibarum.inspector.core;

import dev.sibarum.inspector.core.Messages.Row;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which rows the rows panel, the events window and Up and Down go through, and as what: every row the run sent, but
 * not one that only repeats another beside it (docs/row-audit.md, step 2). The tape keeps every row as it came; only
 * the listing leaves these out. Fed a stretch of rows in the order they arrived, so that a row is seen after those its
 * thread wrote before it; one per walk over a stretch, since it remembers what each thread wrote last.
 *
 * <ul>
 *   <li>{@code uncaused <thread>}: written before a publish with no cause, which the publish's own empty cause
 *       column already says.</li>
 *   <li>{@code <topic> depth} of 1: the mailbox held only what was just put in it. A depth above 1, a backlog, is
 *       kept.</li>
 *   <li>{@code tick rounds} and {@code tick delivered}: {@code tick.ran} after them says both.</li>
 *   <li>{@code pump delivered}, and each {@code <topic> batch <n>} the drain emptied: said on the {@code pump drain}
 *       its thread writes next, as {@code 460.1us, delivered 30 to main.mutations}; and a drain that delivered nothing,
 *       every pass's look at an empty queue, is left out with them.</li>
 * </ul>
 *
 * Not the Inspector's own readings of its process either ({@link ProcessMeter}), which arrive four times a second and
 * are read only by the strip's CPU and Memory.
 */
final class Listing {

    static final String DELIVERED = "pump delivered";
    static final String DRAIN = "pump drain";

    /** What each thread's last {@code pump delivered} said, until its drain's row takes it. */
    private final Map<String, Long> delivered = new HashMap<>();
    /** The mailboxes each thread's drain emptied so far, {@code main.mutations 30}, until its drain's row takes them. */
    private final Map<String, List<String>> batches = new HashMap<>();

    private static final String BATCH = " batch";
    private static final String GUI = "vexelray.gui.";

    /** {@code r} as the listing shows it, or null when it leaves it out. */
    Row shown(Row r) {
        if (ProcessMeter.isSample(r)) {
            return null;
        }
        if (!r.lane().equals("bus")) {
            return r;
        }
        String kind = r.kind();
        if (kind.endsWith(BATCH)) {
            String topic = kind.substring(0, kind.length() - BATCH.length());
            String mailbox = topic.startsWith(GUI) ? topic.substring(GUI.length()) : topic;
            batches.computeIfAbsent(r.thread(), t -> new ArrayList<>()).add(mailbox + " " + r.detail().strip());
            return null;
        }
        if (kind.equals(DELIVERED)) {
            delivered.put(r.thread(), count(r.detail()));
            return null;
        }
        if (kind.equals(DRAIN)) {
            Long n = delivered.remove(r.thread());
            List<String> from = batches.remove(r.thread());
            if (n == null || n < 0) {
                return r;   // its count was in a stretch not walked: shown as written
            }
            String to = from == null ? ""
                    : from.size() == 1 ? " to " + from.getFirst().substring(0, from.getFirst().lastIndexOf(' '))
                    : ": " + String.join(", ", from);
            return n == 0 ? null : new Row(r.seq(), r.atNanos(), r.wallNanos(), r.frame(), r.thread(), r.lane(), kind,
                    r.detail() + ", delivered " + n + to, r.cause());
        }
        if (kind.startsWith("uncaused ") || kind.equals("tick rounds") || kind.equals("tick delivered")) {
            return null;
        }
        if (kind.endsWith(" depth") && count(r.detail()) == 1) {
            return null;
        }
        return r;
    }

    private static long count(String detail) {
        try {
            return Long.parseLong(detail.strip());
        } catch (NumberFormatException notACount) {
            return -1L;
        }
    }
}

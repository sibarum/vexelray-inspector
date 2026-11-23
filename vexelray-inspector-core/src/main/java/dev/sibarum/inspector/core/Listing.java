package dev.sibarum.inspector.core;

import dev.sibarum.inspector.core.Messages.Row;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Which rows the rows panel, the events window and Up and Down go through, and as what: every row the run sent, but
 * not one that only repeats another beside it, and in words where a row's own detail says nothing a reader can use
 * (docs/row-audit.md, steps 2 and 3). The tape keeps every row as it came; only the listing changes them. Fed a stretch
 * of rows in the order they arrived, so that a row is seen after those written before it; one per walk over a
 * stretch, since it remembers what each thread wrote last.
 *
 * <p>Left out, since another row says it:
 * <ul>
 *   <li>{@code uncaused <thread>}: written before a publish with no cause, which the publish's own empty cause
 *       column already says.</li>
 *   <li>{@code <topic> depth} of 1: the mailbox held only what was just put in it. A depth above 1, a backlog, is
 *       kept.</li>
 *   <li>{@code tick rounds} and {@code tick delivered}: {@code tick.ran} after them says both.</li>
 *   <li>{@code pump delivered}, and each {@code <topic> batch <n>} the drain emptied: said on the {@code pump drain}
 *       its thread writes next, as {@code 460.1us, delivered 30 to main.mutations}; and a drain that delivered nothing,
 *       every pass's look at an empty queue, is left out with them.</li>
 *   <li>The clock's baton passes, {@code gate.open -> shred-49} and the {@code gate.woke} it causes: said on the
 *       kernel's {@code handoff} that holds them, as {@code 43.9us, shred-49's turn: woke 9.3us after, ran 18.4us,
 *       back 9.5us later}.</li>
 *   <li>A lane's {@code wake} ({@code message on logic}): said on the {@code logic park} it ended, written after it,
 *       which takes its cause, as {@code parked 21.90ms, until a message from vexel-source-link-rows}.</li>
 * </ul>
 *
 * <p>Said in words: the frame loop's {@code wake} ({@code mutation on Gui@1aa7ecca}), {@code wake.post},
 * {@code layout.publish} and {@code effect@<clock>}.
 *
 * <p>Not the Inspector's own readings of its process either ({@link ProcessMeter}), which arrive four times a second and
 * are read only by the strip's CPU and Memory.
 */
final class Listing {

    static final String DELIVERED = "pump delivered";
    static final String DRAIN = "pump drain";
    static final String GATE_OPEN = "gate.open";
    static final String GATE_WOKE = "gate.woke";
    static final String HANDOFF = "handoff";

    /** What each thread's last {@code pump delivered} said, until its drain's row takes it. */
    private final Map<String, Long> delivered = new HashMap<>();
    /** The mailboxes each thread's drain emptied so far, {@code main.mutations 30}, until its drain's row takes them. */
    private final Map<String, List<String>> batches = new HashMap<>();

    /** The thread each thread last handed the baton to, until its {@code handoff} takes it. */
    private final Map<String, String> handedTo = new HashMap<>();
    /** When each thread's gate was last opened, until it wakes. */
    private final Map<String, Long> openedAt = new HashMap<>();
    /** When each thread last woke at its gate. */
    private final Map<String, Long> wokeAt = new HashMap<>();
    /** How long each thread last took to wake after its gate was opened. */
    private final Map<String, Long> wokeAfter = new HashMap<>();
    /** How long each thread last held the baton, from waking to handing it on. */
    private final Map<String, Long> heldFor = new HashMap<>();

    /** The wake that will end each lane's park, by the lane's name ({@code logic}), until the park's row takes it. */
    private final Map<String, Row> wakes = new HashMap<>();

    private static final String BATCH = " batch";
    private static final String GUI = "vexelray.gui.";
    private static final String MESSAGE_ON = "message on ";
    private static final String PARK = " park";

    /** {@code r} as the listing shows it, or null when it leaves it out. */
    Row shown(Row r) {
        if (ProcessMeter.isSample(r)) {
            return null;
        }
        return switch (r.lane()) {
            case "bus" -> bus(r);
            case "time" -> time(r);
            case "frame" -> frame(r);
            case "layout" -> r.kind().equals("layout.publish") ? said(r, published(r.detail())) : r;
            case "anim" -> r.kind().startsWith("effect@")
                    ? said(r, r.detail() + ", an effect on the " + r.kind().substring("effect@".length()) + " clock")
                    : r;
            default -> r;
        };
    }

    private Row bus(Row r) {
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
            return n == 0 ? null : said(r, r.detail() + ", delivered " + n + to);
        }
        if (kind.equals("wake") && r.detail().startsWith(MESSAGE_ON)) {
            wakes.put(r.detail().substring(MESSAGE_ON.length()), r);
            return null;
        }
        if (kind.endsWith(PARK)) {
            Row wake = wakes.remove(kind.substring(0, kind.length() - PARK.length()));
            return wake == null ? said(r, "parked " + r.detail())
                    : new Row(r.seq(), r.atNanos(), r.wallNanos(), r.frame(), r.thread(), r.lane(), kind,
                            "parked " + r.detail() + ", until a message from " + wake.thread(), wake.cause());
        }
        if (kind.startsWith("uncaused ") || kind.equals("tick rounds") || kind.equals("tick delivered")) {
            return null;
        }
        if (kind.endsWith(" depth") && count(r.detail()) == 1) {
            return null;
        }
        return r;
    }

    /**
     * The clock's baton: the kernel opens a shred's gate and waits at its own, the shred wakes, runs and opens the
     * kernel's, and the kernel's {@code handoff} span ends. Four marks and a span, said as the span.
     */
    private Row time(Row r) {
        String kind = r.kind();
        String thread = r.thread();
        if (kind.equals(GATE_OPEN)) {
            String to = r.detail().startsWith("-> ") ? r.detail().substring(3) : r.detail();
            handedTo.put(thread, to);
            openedAt.put(to, r.atNanos());
            Long woke = wokeAt.get(thread);
            if (woke != null) {
                heldFor.put(thread, r.atNanos() - woke);
            }
            return null;
        }
        if (kind.equals(GATE_WOKE)) {
            wokeAt.put(thread, r.atNanos());
            Long opened = openedAt.remove(thread);
            if (opened != null) {
                wokeAfter.put(thread, r.atNanos() - opened);
            }
            return null;
        }
        if (kind.equals(HANDOFF)) {
            String to = handedTo.remove(thread);
            if (to == null) {
                return r;   // its baton passes were in a stretch not walked: shown as written
            }
            List<String> parts = new ArrayList<>();
            Long woke = wokeAfter.remove(to);
            if (woke != null) {
                parts.add("woke " + us(woke) + " after");
            }
            Long held = heldFor.remove(to);
            if (held != null) {
                parts.add("ran " + us(held));
            }
            Long back = wokeAfter.remove(thread);
            if (back != null) {
                parts.add("back " + us(back) + " later");
            }
            return said(r, r.detail() + ", " + to + "'s turn" + (parts.isEmpty() ? "" : ": " + String.join(", ", parts)));
        }
        return r;
    }

    /** The frame loop's wakes: {@code mutation on Gui@1aa7ecca}, and the nudge through the OS queue. */
    private static Row frame(Row r) {
        if (r.kind().equals("wake.post")) {
            return said(r, "woke the main thread through its OS message queue");
        }
        if (r.kind().equals("wake")) {
            int on = r.detail().lastIndexOf(" on ");
            if (on < 0) {
                return r;
            }
            String why = r.detail().substring(0, on);
            String what = switch (why) {
                case "mutation" -> "a GUI change";
                case "widget message" -> "a widget's message";
                case "injected input" -> "input from automation";
                default -> why;
            };
            return said(r, what + " woke a window's frame loop (" + r.detail().substring(on + 4) + ")");
        }
        return r;
    }

    /** {@code v3 nodes=580}, said. */
    private static String published(String detail) {
        String[] words = detail.strip().split(" ");
        if (words.length != 2 || !words[0].startsWith("v") || !words[1].startsWith("nodes=")) {
            return detail;
        }
        return "the window's layout, version " + words[0].substring(1) + " (" + words[1].substring("nodes=".length())
                + " nodes), published for readers";
    }

    private static Row said(Row r, String detail) {
        return new Row(r.seq(), r.atNanos(), r.wallNanos(), r.frame(), r.thread(), r.lane(), r.kind(), detail, r.cause());
    }

    /** A gap, written as the probe writes a span's: {@code 9.3us}, {@code 1.84ms}. */
    private static String us(long nanos) {
        return nanos < 1_000_000L ? String.format(Locale.ROOT, "%.1fus", nanos / 1e3)
                : String.format(Locale.ROOT, "%.2fms", nanos / 1e6);
    }

    private static long count(String detail) {
        try {
            return Long.parseLong(detail.strip());
        } catch (NumberFormatException notACount) {
            return -1L;
        }
    }
}

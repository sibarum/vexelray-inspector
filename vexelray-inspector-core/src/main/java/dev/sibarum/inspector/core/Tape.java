package dev.sibarum.inspector.core;

import dev.sibarum.inspector.core.Messages.Row;
import dev.sibarum.inspector.core.Messages.RowsAround;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * The retained rows of a run, a second at a time, each second beside a checkpoint of the {@link Model} as it stood
 * when that second began (vexelray-inspector's {@code docs/design.md} section 8). Replaced, never changed.
 *
 * <p><b>The past, recomputed.</b> The model as of a moment is its second's checkpoint with that second's rows up to
 * the moment folded on ({@link #asOf}), by the same {@link Model#fold} the bench folds live with: at most a second's
 * rows of work, and exactly what the bench showed then, by construction rather than by keeping pictures.
 *
 * <p><b>What a batch costs.</b> {@link #add} copies the list of seconds and adds the batch to the newest second's
 * rows without copying them ({@link Appended}), so a batch costs about its own rows. A second holds the rows that
 * arrived while it was the newest, in their order; a row stamped earlier than its second began (another thread's, arriving late) is
 * kept there, where it was folded live.
 *
 * @param seconds oldest first
 */
public record Tape(List<Second> seconds) {

    /** How much time a checkpoint covers. */
    static final long SECOND = 1_000_000_000L;

    /** Nothing kept yet. */
    static final Tape EMPTY = new Tape(List.of());

    public Tape {
        seconds = List.copyOf(seconds);
    }

    /**
     * One second of the tape.
     *
     * @param fromNanos when it begins, on the machine's clock
     * @param start     the model as it stood then
     * @param rows      the rows that arrived while it was the newest second, in their order
     * @param causes    the causes its rows carry, as a filter that can say one is there when it is not, never the other
     *                  way: so that a path reads the seconds its cause is in, not the whole tape
     * @param oldestNanos the earliest stamp among its rows, earlier than {@code fromNanos} when a late thread's row
     *                  arrived in it; so that a row kept more than a second after it was stamped is still found
     */
    public record Second(long fromNanos, Model start, List<Row> rows, Causes causes, long oldestNanos) {
        public Second {
            rows = Appended.of(rows);
        }
    }

    /**
     * The causes some rows carry, two bits of {@link #BITS} for each: about 300 causes a second leave a cause not there
     * said to be there about one time in fifty. Replaced, never changed.
     */
    public static final class Causes {

        static final int BITS = 4096;
        static final Causes NONE = new Causes(new long[BITS / 64]);

        private final long[] bits;

        private Causes(long[] bits) {
            this.bits = bits;
        }

        /** These causes and those of {@code rows}. */
        Causes plus(List<Row> rows) {
            long[] more = bits.clone();
            for (Row r : rows) {
                if (!r.cause().isEmpty()) {
                    add(more, r.cause());
                }
                // A draw runs in its pass's cause and names the causes it showed: it is a hop of theirs too.
                if (Model.isDraw(r)) {
                    for (String shown : Model.shownBy(r)) {
                        add(more, shown);
                    }
                }
            }
            return new Causes(more);
        }

        private static void add(long[] bits, String cause) {
            int h = cause.hashCode();
            set(bits, h);
            set(bits, h >>> 16 ^ h * 31);
        }

        /** Whether {@code cause} may be among them: false only when it is not. */
        boolean mayHave(String cause) {
            int h = cause.hashCode();
            return isSet(h) && isSet(h >>> 16 ^ h * 31);
        }

        private static void set(long[] bits, int h) {
            int bit = h & (BITS - 1);
            bits[bit >>> 6] |= 1L << bit;
        }

        private boolean isSet(int h) {
            int bit = h & (BITS - 1);
            return (bits[bit >>> 6] & 1L << bit) != 0;
        }
    }

    boolean isEmpty() {
        return seconds.isEmpty();
    }

    /** When the oldest kept second begins: as far back as the cursor can go. */
    long oldestNanos() {
        return seconds.isEmpty() ? 0L : seconds.getFirst().fromNanos();
    }

    /**
     * This tape with {@code batch} kept: a new second begun, with its checkpoint, for each row that crosses into one,
     * and the seconds wholly before {@code retainNanos} of {@code newestNanos} let go.
     */
    Tape add(List<Row> batch, long newestNanos, long retainNanos) {
        if (batch.isEmpty()) {
            return this;
        }
        List<Second> out = new ArrayList<>(seconds);
        long from;
        Model start;
        Appended<Row> rows;
        Causes causes;
        long oldest;
        if (out.isEmpty()) {
            from = batch.getFirst().atNanos();
            start = Model.EMPTY;
            rows = Appended.of();
            causes = Causes.NONE;
            oldest = Long.MAX_VALUE;
        } else {
            Second last = out.removeLast();
            from = last.fromNanos();
            start = last.start();
            rows = Appended.of(last.rows());
            causes = last.causes();
            oldest = last.oldestNanos();
        }
        // The batch a run at a time, each run inside one second.
        int run = 0;
        for (int i = 0; i < batch.size(); i++) {
            Row r = batch.get(i);
            if (r.atNanos() >= from + SECOND) {
                List<Row> part = batch.subList(run, i);
                rows = rows.plus(part);
                run = i;
                out.add(new Second(from, start, rows, causes.plus(part), oldest(oldest, part)));
                start = start.fold(rows, Long.MAX_VALUE);
                from += SECOND * ((r.atNanos() - from) / SECOND);
                rows = Appended.of();
                causes = Causes.NONE;
                oldest = Long.MAX_VALUE;
            }
        }
        List<Row> part = batch.subList(run, batch.size());
        out.add(new Second(from, start, rows.plus(part), causes.plus(part), oldest(oldest, part)));
        long cut = Bench.since(newestNanos, retainNanos);
        while (out.size() > 1 && out.get(1).fromNanos() <= cut) {
            out.removeFirst();
        }
        return new Tape(out);
    }

    /** The earlier of {@code oldest} and the earliest stamp among {@code rows}. */
    private static long oldest(long oldest, List<Row> rows) {
        for (Row r : rows) {
            oldest = Math.min(oldest, r.atNanos());
        }
        return oldest;
    }

    /**
     * The rows kept that {@code cause}'s are among, in the order they were folded: those of every second that may
     * hold one, which is what an event's path is read from ({@link Model#pathOf}).
     */
    List<Row> rowsOf(String cause) {
        List<Row> out = new ArrayList<>();
        for (Second s : seconds) {
            if (s.causes().mayHave(cause)) {
                out.addAll(s.rows());
            }
        }
        return out;
    }

    /** The model as of {@code atNanos}: its second's checkpoint, with that second's rows up to it folded on. */
    Model asOf(long atNanos) {
        Second at = secondAt(atNanos);
        return at == null ? Model.EMPTY : at.start().fold(at.rows(), atNanos);
    }

    /** The order the rows panel shows rows in: by time, then by sequence. */
    static final Comparator<Row> ORDER = Comparator.comparingLong(Row::atNanos).thenComparingLong(Row::seq);

    /** How many of the newest rows {@link #newest} looks among: arrival order is time order but for a late thread's. */
    static final int TAIL = 256;

    /**
     * The {@code count} rows around {@code atNanos} in {@link #ORDER}, the newest at or before it selected, with half
     * the rest after it where there are that many, for {@code run}'s rows panel. A row is kept in the second it is
     * stamped in or a later one, where it arrived, so the rows near a moment are read from its second and the ones
     * either side, and a row kept in a later second still, found by its {@link Second#oldestNanos}.
     */
    RowsAround around(String run, long atNanos, int count) {
        return around(run, key(atNanos), count);
    }

    /** As {@link #around(String, long, int)}, about {@code pivot}: a row kept, selected, or a {@link #key}. */
    RowsAround around(String run, Row pivot, int count) {
        long atNanos = pivot.atNanos();
        List<Row> before = new ArrayList<>(count + 1);
        List<Row> after = new ArrayList<>(count + 1);
        int at = 0;
        while (at + 1 < seconds.size() && seconds.get(at + 1).fromNanos() <= atNanos) {
            at++;
        }
        Listing listing = new Listing();
        // Past the second after the pivot's, only a second holding a row later than a second, and only that row.
        long bound = at + 2 < seconds.size() ? seconds.get(at + 2).fromNanos() : Long.MAX_VALUE;
        for (int i = Math.max(0, at - 1); i < seconds.size(); i++) {
            boolean beyond = i > at + 1;
            if (beyond && seconds.get(i).oldestNanos() >= bound) {
                continue;
            }
            for (Row kept : seconds.get(i).rows()) {
                Row r = listing.shown(kept);
                if (r == null || beyond && r.atNanos() >= bound) {
                    continue;
                }
                if (ORDER.compare(r, pivot) <= 0) {
                    keep(before, r, count, true);
                } else {
                    keep(after, r, count, false);
                }
            }
        }
        return window(run, before, after, count);
    }

    /**
     * What a moment is among rows in {@link #ORDER}: after every row stamped then, and before every row stamped later.
     */
    static Row key(long atNanos) {
        return new Row(Long.MAX_VALUE, atNanos, "", "", "", "");
    }

    /**
     * The row next after {@code from} in {@link #ORDER}, or the one before it when {@code back}; null when there is none.
     * Read from the second {@code from} is in onward, or back from the one after it, since a late row is kept a second
     * after it was stamped, until a second has one and the next has been read too; then any later second whose
     * {@link Second#oldestNanos} says it holds a row later still that could be nearer.
     */
    Row next(Row from, boolean back) {
        int at = 0;
        while (at + 1 < seconds.size() && seconds.get(at + 1).fromNanos() <= from.atNanos()) {
            at++;
        }
        Row best = null;
        int more = -1;
        int first = back ? Math.min(at + 1, seconds.size() - 1) : at;
        int highest = first;
        for (int i = first; i >= 0 && i < seconds.size() && more != 0; i += back ? -1 : 1) {
            best = nearer(seconds.get(i), from, back, best);
            highest = Math.max(highest, i);
            more = best == null ? -1 : more < 0 ? 1 : more - 1;
        }
        // A row kept more than a second after it was stamped: in a later second, found by its oldest stamp.
        for (int i = highest + 1; i < seconds.size(); i++) {
            long bound = back ? from.atNanos() : best == null ? Long.MAX_VALUE : best.atNanos();
            if (seconds.get(i).oldestNanos() <= bound) {
                best = nearer(seconds.get(i), from, back, best);
            }
        }
        return best;
    }

    /** The row of {@code second} next after {@code from} (before it, when {@code back}), or {@code best} if nearer. */
    private static Row nearer(Second second, Row from, boolean back, Row best) {
        // Each second walked in the order it arrived, whichever way the seconds are taken.
        Listing listing = new Listing();
        for (Row kept : second.rows()) {
            Row r = listing.shown(kept);
            if (r == null) {
                continue;
            }
            int c = ORDER.compare(r, from);
            if (back ? c < 0 && (best == null || ORDER.compare(r, best) > 0)
                    : c > 0 && (best == null || ORDER.compare(r, best) < 0)) {
                best = r;
            }
        }
        return best;
    }

    /**
     * The rows stamped within {@code spanNanos} of {@code atNanos}, either side, in the order they were folded: read
     * from the seconds that may hold them, the one after the last too, since a late row is kept where it arrived. Only
     * those {@code which} takes.
     */
    List<Row> near(long atNanos, long spanNanos, Predicate<Row> which) {
        List<Row> out = new ArrayList<>();
        long from = atNanos - spanNanos;
        long to = atNanos + spanNanos;
        for (int i = 0; i < seconds.size(); i++) {
            Second s = seconds.get(i);
            boolean ended = i + 1 < seconds.size() && seconds.get(i + 1).fromNanos() <= from;
            if (ended || s.fromNanos() > to + SECOND) {
                continue;
            }
            for (Row r : s.rows()) {
                if (r.atNanos() >= from && r.atNanos() <= to && which.test(r)) {
                    out.add(r);
                }
            }
        }
        return out;
    }

    /**
     * The rows stamped at or after {@code fromNanos}, read back from the newest to arrive, in no order: what a ledger
     * following the newest row reads on every batch, rather than whole seconds. A row arriving more than {@link #LATE}
     * after another stamped later is not found. Only those {@code which} takes.
     */
    List<Row> since(long fromNanos, Predicate<Row> which) {
        List<Row> out = new ArrayList<>();
        for (int i = seconds.size() - 1; i >= 0; i--) {
            List<Row> rows = seconds.get(i).rows();
            for (int j = rows.size() - 1; j >= 0; j--) {
                Row r = rows.get(j);
                if (r.atNanos() >= fromNanos) {
                    if (which.test(r)) {
                        out.add(r);
                    }
                } else if (r.atNanos() < fromNanos - LATE) {
                    return out;
                }
            }
        }
        return out;
    }

    /** How far out of time order {@link #since} reads past the moment it is asked for: a late thread's rows. */
    static final long LATE = 100_000_000L;

    /** The {@code count} newest rows, the newest selected, read from the last {@link #TAIL} to arrive. */
    RowsAround newest(String run, int count) {
        // The tail found newest first, then listed oldest first: a drain is said with the count written before it.
        List<Row> tail = new ArrayList<>(TAIL);
        for (int i = seconds.size() - 1; i >= 0 && tail.size() < TAIL; i--) {
            List<Row> rows = seconds.get(i).rows();
            for (int j = rows.size() - 1; j >= 0 && tail.size() < TAIL; j--) {
                tail.add(rows.get(j));
            }
        }
        List<Row> before = new ArrayList<>(count + 1);
        Listing listing = new Listing();
        for (int j = tail.size() - 1; j >= 0; j--) {
            Row r = listing.shown(tail.get(j));
            if (r != null) {
                keep(before, r, count, true);
            }
        }
        return window(run, before, List.of(), count);
    }

    /** {@code before}'s newest selected, and as many of {@code after} as fill half of {@code count}, or what is left. */
    private static RowsAround window(String run, List<Row> before, List<Row> after, int count) {
        int late = Math.min(after.size(), count / 2);
        int early = Math.min(before.size(), count - late);
        late = Math.min(after.size(), count - early);
        List<Row> rows = new ArrayList<>(early + late);
        rows.addAll(before.subList(before.size() - early, before.size()));
        rows.addAll(after.subList(0, late));
        return new RowsAround(run, rows, early - 1);
    }

    /**
     * Put {@code r} into {@code kept}, which is in {@link #ORDER} and keeps at most {@code count}: the newest of them,
     * or the oldest.
     */
    private static void keep(List<Row> kept, Row r, int count, boolean newest) {
        if (kept.size() == count && (newest ? ORDER.compare(r, kept.getFirst()) <= 0
                : ORDER.compare(r, kept.getLast()) >= 0)) {
            return;
        }
        int i = Collections.binarySearch(kept, r, ORDER);
        kept.add(i < 0 ? -i - 1 : i, r);
        if (kept.size() > count) {
            if (newest) {
                kept.removeFirst();
            } else {
                kept.removeLast();
            }
        }
    }

    /** The last row to arrive, or the first when not {@code last}; null when none has. */
    Row arrived(boolean last) {
        for (int i = 0; i < seconds.size(); i++) {
            List<Row> rows = seconds.get(last ? seconds.size() - 1 - i : i).rows();
            if (!rows.isEmpty()) {
                return last ? rows.getLast() : rows.getFirst();
            }
        }
        return null;
    }

    /** The second {@code atNanos} is in, the newest that begins by then; null when the tape begins after it. */
    Second secondAt(long atNanos) {
        Second at = null;
        for (Second s : seconds) {
            if (s.fromNanos() > atNanos) {
                break;
            }
            at = s;
        }
        return at;
    }
}

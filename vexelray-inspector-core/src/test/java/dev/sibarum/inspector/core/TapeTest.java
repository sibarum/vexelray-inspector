package dev.sibarum.inspector.core;

import dev.sibarum.inspector.core.Messages.Row;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The tape's seconds, and which of them a cause's rows are read from. */
class TapeTest {

    private static final long S = Tape.SECOND;

    private static Row row(long seq, long at, String cause) {
        return new Row(seq, at, 0L, 1L, "vexel-logic", "bus", "send", "Rows from Bench 1", cause);
    }

    @Test
    void aCausesRowsAreReadFromTheSecondsItIsInAndAddedABatchAtATime() {
        Tape tape = Tape.EMPTY;
        List<Row> rows = List.of(
                row(1, 10 * S, "76673.o00.1"),
                row(2, 10 * S + 1, "76673.t03.9"),
                row(3, 11 * S + 5, "76673.t03.10"),
                row(4, 12 * S + 7, "76673.o00.1"),
                row(5, 12 * S + 8, "76673.t03.11"));
        for (Row r : rows) {
            tape = tape.add(List.of(r), r.atNanos(), Bench.RETAIN);
        }
        assertEquals(3, tape.seconds().size());
        assertEquals(rows.subList(0, 2), tape.seconds().getFirst().rows(), "a second's rows, added a batch at a time");
        List<Row> read = tape.rowsOf("76673.o00.1");
        assertEquals(List.of(rows.get(0), rows.get(1), rows.get(3), rows.get(4)), read,
                "the first and last seconds, which hold its rows, and not the one between");
        assertEquals(List.of(), tape.rowsOf("76673.c11.2"));
    }

    @Test
    void aDrawsSecondIsReadForTheCausesItShowedThoughItRunsInItsPasss() {
        Row click = row(1, 10 * S, "76673.i01.4");
        Row draw = new Row(2, 11 * S + 3, 0L, 9L, "main", "draw", Model.DRAW_RAN, "#12 76673.i01.4 +1", "76673.t03.40");
        Tape tape = Tape.EMPTY.add(List.of(click), click.atNanos(), Bench.RETAIN)
                .add(List.of(draw), draw.atNanos(), Bench.RETAIN);
        assertEquals(List.of(click, draw), tape.rowsOf("76673.i01.4"),
                "the click's second, and the next one, where the draw that showed it is");
    }

    @Test
    void theRowsAroundAMomentAreInOrderOfTimeThoughALateOneArrivedInTheNextSecond() {
        Row a = row(1, 10 * S, "");
        Row b = row(2, 10 * S + 5, "");
        Row c = row(3, 11 * S + 1, "");
        Row late = row(9, 10 * S + 7, "");   // another thread's, arriving after the second had turned
        Row d = row(4, 11 * S + 2, "");
        Tape tape = Tape.EMPTY.add(List.of(a, b), b.atNanos(), Bench.RETAIN)
                .add(List.of(c, late, d), d.atNanos(), Bench.RETAIN);
        assertEquals(2, tape.seconds().size());
        Messages.RowsAround around = tape.around("run", 10 * S + 7, 5);
        assertEquals(List.of(a, b, late, c, d), around.rows(), "in order of time, the late one where it was stamped");
        assertEquals(2, around.selected(), "the newest at or before the moment");
        assertEquals(List.of(b, late, c, d), tape.newest("run", 4).rows(), "the newest, from where they arrived");
        assertEquals(-1, Tape.EMPTY.around("run", 0L, 4).selected(), "none");
    }

    @Test
    void aRowArrivingSecondsLateIsStillFoundAroundItsMomentAndSteppedOnto() {
        Row a = row(1, 10 * S, "");
        Row b = row(2, 10 * S + 5, "");
        Row c = row(3, 11 * S + 1, "");
        Row d = row(4, 12 * S + 1, "");
        Row late = row(9, 10 * S + 7, "");   // a parked thread's, arriving three seconds after it was stamped
        Row e = row(5, 13 * S + 2, "");
        Tape tape = Tape.EMPTY.add(List.of(a, b), b.atNanos(), Bench.RETAIN)
                .add(List.of(c), c.atNanos(), Bench.RETAIN)
                .add(List.of(d), d.atNanos(), Bench.RETAIN)
                .add(List.of(late, e), e.atNanos(), Bench.RETAIN);
        assertEquals(4, tape.seconds().size());
        assertEquals(10 * S + 7, tape.seconds().get(2).oldestNanos(), "kept in the second it arrived in, d's");
        assertEquals(List.of(a, b, late, c), tape.around("run", 10 * S + 7, 5).rows(),
                "the late row where it was stamped; d's second holds it, but d is past the seconds either side");
        assertEquals(late, tape.next(b, false), "Down from b");
        assertEquals(c, tape.next(late, false));
        assertEquals(late, tape.next(c, true), "Up from c");
        assertEquals(b, tape.next(late, true));
    }

    @Test
    void theProcessReadingsAreKeptButNotListedOrSteppedOnto() {
        Row a = row(1, 10 * S, "");
        Row reading = ProcessMeter.row(new ProcessMeters.Sample(1_000_000L, 300L << 20, 16L << 30, 8L << 30, 20),
                10 * S + 3);
        Row b = row(2, 10 * S + 5, "");
        Tape tape = Tape.EMPTY.add(List.of(a, reading, b), b.atNanos(), Bench.RETAIN);
        assertEquals(List.of(reading), tape.near(10 * S, S, ProcessMeter::isSample), "kept, for CPU and Memory");
        assertEquals(List.of(a, b), tape.around("run", 10 * S + 4, 5).rows(), "not in the rows around a moment");
        assertEquals(List.of(a, b), tape.newest("run", 5).rows(), "nor among the newest");
        assertEquals(b, tape.next(a, false), "a step goes over it");
        assertEquals(a, tape.next(b, true), "both ways");
    }

    private static Row bus(long seq, String kind, String detail) {
        return new Row(seq, 10 * S + seq * 1_000, 0L, 24L, "main", "bus", kind, detail, "");
    }

    @Test
    void aRowThatOnlyRepeatsAnotherIsKeptButNotListed() {
        // A publish of a GUI change, two drains (one empty), and a tick, as a run of the Inspector wrote them.
        Row uncaused = bus(1, "uncaused main", "1");
        Row depth = bus(2, "vexelray.gui.main.mutations depth", "1");
        Row publish = bus(3, "vexelray.gui.main.mutations", "418.6us");
        Row backlog = bus(4, "vexelray.gui.main.input depth", "3");
        Row none = bus(5, "pump delivered", "0");
        Row empty = bus(6, "pump drain", "19.8us");
        Row batch = bus(7, "vexelray.gui.main.mutations batch", "30");
        Row thirty = bus(8, "pump delivered", "30");
        Row drain = bus(9, "pump drain", "460.1us");
        Row rounds = bus(10, "tick rounds", "2");
        Row delivered = bus(11, "tick delivered", "2");
        Row ran = bus(12, "tick.ran", "#1 logic 2 rounds 2 delivered");
        List<Row> rows = List.of(uncaused, depth, publish, backlog, none, empty, batch, thirty, drain, rounds,
                delivered, ran);
        Tape tape = Tape.EMPTY.add(rows, ran.atNanos(), Bench.RETAIN);
        Row said = new Row(9, drain.atNanos(), 0L, 24L, "main", "bus", "pump drain",
                "460.1us, delivered 30 to main.mutations", "");
        List<Row> listed = List.of(publish, backlog, said, ran);
        assertEquals(listed, tape.newest("run", 12).rows(), "the newest, the drain saying what it delivered");
        assertEquals(listed, tape.around("run", ran.atNanos(), 12).rows(), "the same around a moment");
        assertEquals(said, tape.next(backlog, false), "a step goes over the empty drain to the one that delivered");
        assertEquals(publish, tape.next(backlog, true), "and back over nothing");
        assertEquals(rows, tape.seconds().getFirst().rows(), "every row is kept as it came");
    }

    private static Row at(long seq, long micros, String thread, String lane, String kind, String detail,
                          String cause) {
        return new Row(seq, 10 * S + micros * 1_000, 0L, 0L, thread, lane, kind, detail, cause);
    }

    @Test
    void aBatonPassAndAParkAreSaidOnTheSpanThatHoldsThem() {
        // One turn of the clock, as a run of the Inspector wrote it: the kernel hands shred-49 the baton and waits.
        Row open = at(1, 0, "kron-kernel", "time", "gate.open", "-> shred-49", "");
        Row woke = at(2, 9, "shred-49", "time", "gate.woke", "", "");
        Row effect = at(3, 15, "shred-49", "anim", "effect@frames", "35.2us", "");
        Row back = at(4, 27, "shred-49", "time", "gate.open", "-> kron-kernel", "");
        Row kernelWoke = at(5, 37, "kron-kernel", "time", "gate.woke", "", "");
        Row handoff = at(6, 42, "kron-kernel", "time", "handoff", "43.9us", "");
        // A message ends logic's park, and the park's span is written after the wake.
        Row wake = at(7, 50, "vexel-source-link-rows", "bus", "wake", "message on logic", "83cc1.o00.10");
        Row park = at(8, 51, "vexel-logic", "bus", "logic park", "21.90ms", "");
        Row timedOut = at(9, 60, "vexel-logic", "bus", "logic park", "500.10ms", "");
        // The frame loop's wake, the nudge after it, and the tree published to readers.
        Row frameWake = at(10, 70, "main", "frame", "wake", "mutation on Gui@1aa7ecca", "83cc1.t05.c9");
        Row post = at(11, 71, "vexel-logic", "frame", "wake.post", "nudging the OS message queue", "");
        Row published = at(12, 80, "main", "layout", "layout.publish", "v3 nodes=580", "83cc1.t05.3");
        List<Row> rows = List.of(open, woke, effect, back, kernelWoke, handoff, wake, park, timedOut, frameWake, post,
                published);
        Tape tape = Tape.EMPTY.add(rows, published.atNanos(), Bench.RETAIN);
        List<Row> listed = tape.newest("run", 12).rows();
        assertEquals(List.of(effect.seq(), handoff.seq(), park.seq(), timedOut.seq(), frameWake.seq(), post.seq(),
                published.seq()), listed.stream().map(Row::seq).toList(), "the gates and the lane's wake left out");
        assertEquals(List.of(
                        "35.2us, an effect on the frames clock",
                        "43.9us, shred-49's turn: woke 9.0us after, ran 18.0us, back 10.0us later",
                        "parked 21.90ms, until a message from vexel-source-link-rows",
                        "parked 500.10ms",
                        "a GUI change woke a window's frame loop (Gui@1aa7ecca)",
                        "woke the main thread through its OS message queue",
                        "the window's layout, version 3 (580 nodes), published for readers"),
                listed.stream().map(Row::detail).toList());
        assertEquals("83cc1.o00.10", listed.get(2).cause(), "the park takes the cause of the message that ended it");
        assertEquals(rows, tape.seconds().getFirst().rows(), "every row is kept as it came");
    }
}

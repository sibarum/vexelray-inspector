package dev.sibarum.inspector.core;

import dev.sibarum.inspector.core.Interactions.Did;
import dev.sibarum.inspector.core.Interactions.Interaction;
import dev.sibarum.inspector.core.Interactions.Outside;
import dev.sibarum.inspector.core.Messages.Row;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Interactions read from rows real runs wrote (recorded 2026-12), cut down to those of their flows: the calculator's
 * explorer buttons, the framework's drag witness, the text editor's jobs, and a flow test of the runtime's that restarts.
 */
class InteractionsTest {

    @Test
    void aPressIsOneInteractionFromItsClickToTheDrawThatShowedIt() throws IOException {
        List<Interaction> runs = read("buttons").runs();
        assertEquals(List.of("ExplorerTools.zoomingIn", "ExplorerTools.zoomingIn", "ExplorerTools.resetting",
                "ExplorerTools.helping"), runs.stream().map(Interaction::name).toList());

        Interaction zoom = runs.getFirst();
        assertEquals("987d9.c16.b", zoom.trigger());
        assertEquals(List.of("zoomIn"), names(zoom));
        assertEquals("main", zoom.steps().getFirst().thread());
        assertEquals(5_760_400L, zoom.tookNanos());
        assertEquals(List.of("#69"), zoom.draws());
        assertEquals(5, zoom.changes());
        assertEquals(1, zoom.relaid());
        assertEquals(1, zoom.redrawn());
        assertFalse(zoom.cancelled());
    }

    @Test
    void aPlayedStepLastsAsLongAsItsMotionAndEveryFrameOfItIsTheRuns() throws IOException {
        Interaction reset = read("buttons").runs().get(2);
        assertEquals(List.of("reset"), names(reset));
        assertTrue(reset.steps().getFirst().tookNanos() > 240_000_000L, "shorter than the glide: " + reset);
        assertEquals(13, reset.draws().size());
    }

    @Test
    void aDragIsOneInteractionWithItsMovesOnOneLine() throws IOException {
        List<Interaction> runs = read("drag").runs();
        assertEquals(1, runs.size());
        List<Did> steps = runs.getFirst().steps();
        assertEquals(List.of("moved", "dropped"), names(runs.getFirst()));
        assertEquals(13, steps.getFirst().times());
        assertEquals(1, steps.getLast().times());
    }

    @Test
    void aJobsStepRunsOnTheJobThreadAndARunCanBeWhatStartsAnother() throws IOException {
        List<Interaction> runs = read("jobs").runs();
        Interaction recall = named(runs, "EditorTrips.recall");
        assertEquals(List.of(Interactions.DECISION, "readSession", "recalled"), names(recall));
        assertEquals("vexel-job-1", recall.steps().get(1).thread());
        assertEquals("vexel-logic", recall.steps().get(2).thread());
        assertEquals("", recall.trigger());
        assertEquals(recall.cause(), named(runs, "EditorTrips.find").trigger());

        Interaction git = named(runs, "Requests.readingGit");
        assertEquals(List.of("readGitStatus", "gitStatusRead"), names(git));
        assertEquals("main", git.steps().getLast().thread(), "a tell is heard after its run ends, and is its still");
    }

    @Test
    void aRestartedRunIsCancelledAndTheOneThatReplacedItIsNot() throws IOException {
        List<Interaction> runs = read("restart").runs();
        assertEquals(2, runs.size());
        assertTrue(runs.getFirst().cancelled());
        assertTrue(runs.getFirst().endedNanos() > 0);
        assertFalse(runs.getLast().cancelled());
        assertEquals(List.of(Interactions.DECISION, "begin", "work#3", "markSaved"), names(runs.getLast()));
    }

    @Test
    void foldedARowAtATimeIsTheSameAsAllAtOnce() throws IOException {
        for (String recording : List.of("buttons", "drag", "jobs", "restart")) {
            Interactions slowly = Interactions.EMPTY;
            for (Row r : rows(recording)) {
                slowly = slowly.fold(List.of(r), Long.MAX_VALUE);
            }
            assertEquals(read(recording), slowly, recording);
        }
    }

    @Test
    void aDecisionIsNamedAndARunSaysWhatItEndedWith() {
        List<Interaction> runs = Interactions.EMPTY.fold(List.of(
                row(1, "main", "bus", "chain app.Saving.save", "begins 1 a.r01.1", "a.i08.1"),
                row(2, "vexel-logic", "bus", "chain app.Saving.save steps", "decide#1.ask 1", "a.r01.1"),
                row(3, "main", "bus", "chain app.Saving.save", "begins 2 a.r01.2", "a.i08.2"),
                // What cut the first is the second's trigger, so the first's end is in that cause, not in its own.
                row(4, "main", "bus", "flow app.Saving.save", "ended dev.vexelray.runtime.flow.Flow.Cancelled.RESTARTED 1",
                        "a.i08.2"),
                row(5, "vexel-logic", "bus", "flow app.Saving.save", "ended app.Written 2", "a.r01.2")),
                Long.MAX_VALUE).runs();
        assertEquals(List.of("ask"), names(runs.getFirst()));
        assertTrue(runs.getFirst().cancelled());
        assertEquals("app.Written", runs.getLast().outcome());
        assertFalse(runs.getLast().cancelled());
    }

    @Test
    void whatIsOutsideIsSaidInWordsWithNumberedThreadsAsOne() {
        List<Messages.Elsewhere> said = Interactions.EMPTY.fold(List.of(
                row(1, "main", "input", "edges", "1", "a.i08.1"),
                row(2, "shred-0", "app", "said", "x", ""),
                row(3, "shred-11", "app", "said", "x", "")), Long.MAX_VALUE)
                .elsewhere(java.util.Map.of("i08", "source input.key"));
        assertEquals(List.of(new Messages.Elsewhere("no cause, on shred-*", -1L, 2),
                new Messages.Elsewhere("source input.key", 1, 1)), said);
    }

    @Test
    void whatNoFlowTookIsCountedByItsSource() {
        Interactions all = Interactions.EMPTY.fold(List.of(
                row(1, "main", "input", "edges", "1", "a.i08.1"),
                row(2, "main", "bus", "chain app.F.go", "begins 1 a.r01.1", "a.i08.1"),
                row(3, "main", "bus", "chain app.F.go steps", "tell#1 2", "a.r01.1"),
                row(4, "main", "input", "edges", "1", "a.i08.2"),
                row(5, "main", "input", "edges", "1", "a.i08.2"),
                row(6, "main", "frame", "frame", "1ms", "a.t07.1"),
                row(7, "worker", "app", "said", "x", "")), Long.MAX_VALUE);
        Outside keys = all.outside().get("i08");
        assertEquals(2, keys.firings());
        assertEquals(1, keys.began());
        assertEquals(1, keys.alone());
        assertEquals(1, all.outside().get("t07").alone());
        assertEquals(1, all.outside().get("@worker").rows());
        assertFalse(all.outside().containsKey("r01"), "a run's rows are its interaction's");
    }

    @Test
    void onlyTheNewestRunsAreKeptAndALetGoRunsRowsAreNotOutside() {
        List<Row> rows = new ArrayList<>();
        for (int i = 1; i <= Interactions.KEPT + 1; i++) {
            rows.add(row(i, "main", "bus", "chain app.F.go", "begins " + i + " a.r01." + Integer.toHexString(i), ""));
        }
        Interactions all = Interactions.EMPTY.fold(rows, Long.MAX_VALUE)
                .fold(List.of(row(9_999, "main", "bus", "chain app.F.go", "ends 1", "a.r01.1")), Long.MAX_VALUE);
        assertEquals(Interactions.KEPT, all.runs().size());
        assertEquals("a.r01.2", all.runs().getFirst().cause());
        assertEquals(List.of("@main"), List.copyOf(all.outside().keySet()));
    }

    private static List<String> names(Interaction i) {
        return i.steps().stream().map(Did::name).toList();
    }

    private static Interaction named(List<Interaction> runs, String name) {
        return runs.stream().filter(i -> i.name().equals(name)).findFirst().orElseThrow();
    }

    private static Row row(long at, String thread, String lane, String kind, String detail, String cause) {
        return new Row(at, at, 0L, 0L, thread, lane, kind, detail, cause);
    }

    private static Interactions read(String recording) throws IOException {
        return Interactions.EMPTY.fold(rows(recording), Long.MAX_VALUE);
    }

    /** seq, t_mono_ns, t_wall, thread, lane, kind, cause, detail. */
    private static List<Row> rows(String recording) throws IOException {
        try (InputStream in = InteractionsTest.class.getResourceAsStream("/interactions/" + recording + ".csv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().skip(1).map(line -> {
                List<String> c = RecordingRows.split(line);
                return new Row(Long.parseLong(c.get(0)), Long.parseLong(c.get(1)), 0L, 0L, c.get(3), c.get(4),
                        c.get(5), c.get(7), c.get(6));
            }).toList();
        }
    }
}

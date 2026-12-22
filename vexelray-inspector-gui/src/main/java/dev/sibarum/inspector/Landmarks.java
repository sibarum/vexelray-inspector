package dev.sibarum.inspector;

/**
 * Every name an automation script may write down, in one place.
 *
 * <p><b>A ref is minted per run; a landmark still means something tomorrow.</b> That is the whole distinction
 * (vexelray-gui/docs/automation.md 5), and it is why these are constants rather than string literals scattered
 * through the view: a landmark is a published contract, so renaming one breaks a script somebody else wrote, and
 * the compiler should be the thing that notices.
 *
 * <p>Where you can, carry <em>state in the accessible name</em>. {@code await <landmark> <text>} is how a driver
 * waits for the application to be ready, and it needs no hook when readiness is declared somewhere the read-model
 * can already see. {@link #STATUS_RUN} works that way: it says which run is inspected, so
 * {@code await status.run Inspecting} waits for the first rows to arrive.
 */
final class Landmarks {

    /** The title bar's wordmark: INSPECT, the gear, R ({@link Wordmark}). */
    static final String WORDMARK = "wordmark";

    /**
     * The run panel in the title bar, and in it the picker of running applications and the button that stops
     * inspecting; and on the status line, how the run was reached ({@code run.text}, which says {@code attached},
     * {@code launched} or {@code replayed} once one is).
     */
    static final String RUN = "run";
    static final String RUN_TEXT = "run.text";
    static final String RUNS = "runs";
    static final String DETACH = "detach";

    /**
     * The topics table, a row a topic, and the line over it that says when it counts a stretch selected, and why there
     * is no graph when there is none.
     */
    static final String TOPICS_CARD = "topics.card";

    /** The rows panel: the raw rows around the cursor, the cursor's row in the accent. */
    static final String ROWS = "rows";
    static final String ROWS_BODY = "rows.body";

    /**
     * The interactions panel, a line a run of a flow; under it the open one's steps; beside it, what was outside every flow,
     * a line a source; and the bodies of the three.
     */
    static final String INTERACTIONS = "interactions";
    static final String INTERACTIONS_BODY = "interactions.body";
    static final String STEPS = "steps";
    static final String STEPS_BODY = "steps.body";
    static final String OUTSIDE = "outside";
    static final String OUTSIDE_BODY = "outside.body";

    /** The threads panel: a line a clock, the turn of it the cursor is in, cut into the four states. */
    static final String THREADS = "threads";
    /** The Run again button, beside Detach (R6). */
    static final String RUN_AGAIN = "run.again";
    /** The replay panel: what running again found, and the table of the sends that differ. */
    static final String REPLAY = "replay";
    static final String REPLAY_TEXT = "replay.text";
    static final String REPLAY_BODY = "replay.body";
    static final String TOPICS_WHY = "topics.why";
    /** The bodies of the topics and threads tables, whose rows a script right-clicks for Copy. */
    static final String TOPICS_CARD_BODY = "topics.card.body";
    static final String THREADS_BODY = "threads.body";

    /**
     * Copy: every table's row menu item, and the key binding's id (Ctrl+C), which copies the selected rows of the table
     * last clicked as CSV, a header line first.
     */
    static final String COPY = "table.copy";

    /**
     * Export frame: the run panel's button, and the key binding's id (Ctrl+E), which saves the panels as of the cursor
     * and the rows of its frame to one CSV file.
     */
    static final String EXPORT = "frame.export";

    /** The graph panel: the declared parts and the arrows between them, drawn. */
    static final String GRAPH = "graph";

    /** Over the graph panel: opens the graph window, as G does. */
    static final String GRAPH_OPEN = "graph.open";

    /**
     * In the graph window: the stage the graph is drawn on, zoomed and moved. A script reaches it as
     * {@code graph.graph.stage}, the window's key before it.
     */
    static final String GRAPH_STAGE = "graph.stage";

    /** On the Cursor card: opens the cursor window, every detail of the cursor's moment with room to scroll. */
    static final String CURSOR_OPEN = "cursor.open";

    /** In the cursor window: its details. A script reaches it as {@code cursor.cursor.details}. */
    static final String CURSOR_DETAILS = "cursor.details";

    /** On the Topics card: opens the topics window, every topic with room to scroll. */
    static final String TOPICS_OPEN = "topics.open";

    /** In the topics window: its table, and the table's body, which its clicks and Copy carry. */
    static final String TOPICS_TABLE = "topics.table";
    static final String TOPICS_BODY = "topics.table.body";

    /** On the Run again card: opens the replay window, every difference with room to scroll. */
    static final String REPLAY_OPEN = "replay.open";

    /** In the replay window: what running again found, its table, and the table's body. */
    static final String REPLAY_WINDOW_TEXT = "replay.window.text";
    static final String REPLAY_WINDOW = "replay.window";
    static final String REPLAY_WINDOW_BODY = "replay.window.body";

    /** On the Events card: opens the events window, a longer stretch of them with room to scroll. */
    static final String EVENTS_OPEN = "events.open";

    /**
     * In the events window: where its stretch is, its Earlier, Later and Back to the cursor buttons, its table, and
     * the table's body.
     */
    static final String EVENTS_WINDOW_TEXT = "events.window.text";
    static final String EVENTS_EARLIER = "events.earlier";
    static final String EVENTS_LATER = "events.later";
    static final String EVENTS_FOLLOW = "events.follow";
    static final String EVENTS_WINDOW = "events.window";
    static final String EVENTS_WINDOW_BODY = "events.window.body";

    /** The timeline: its lanes, the present at their right edge. */
    static final String TIMELINE = "timeline";

    /** The lanes, one band a clock: a click on one focuses it and goes to the event nearest it. */
    static final String LANES = "lanes";

    /** The details panel, under the lanes. */
    static final String DETAILS = "details";

    /**
     * One value in it: this, then its label in lower case with a dash for each space ({@code detail.clock-time},
     * {@code detail.schema}); see {@link #detail}.
     */
    static final String DETAIL = "detail.";

    /** The readouts line, over the second before the cursor, or over the stretch selected ("Selected ..."). */
    static final String READOUTS = "readouts";

    /**
     * The strip of stats over the timeline: FPS, frame time, how busy the main thread and the logic were, and the
     * process's CPU and memory.
     */
    static final String GLANCE = "glance";

    /**
     * One tile of it: this, then its name in lower case with a dash for each space ({@code glance.fps},
     * {@code glance.main-thread}, {@code glance.cpu}); its text is the figure, then its note under it.
     */
    static final String GLANCE_TILE = "glance.";

    /**
     * The buttons at the readouts line's right end that go to a stretch's longest main-thread pass, logic tick and draw
     * (by its recording); enabled while a stretch is selected.
     */
    static final String LONGEST_PASS = "longest.pass";
    static final String LONGEST_TICK = "longest.tick";
    static final String LONGEST_DRAW = "longest.draw";

    /** The button at the focused lane's right end that follows the present again, as End does. */
    static final String FOLLOW = "follow";

    /**
     * The pause button in every window's title bar, the same name in each window's tree: a pause mark while following,
     * a play mark while paused ({@link PauseButton}).
     */
    static final String PAUSE = "pause";

    /**
     * The banner over the lanes saying what makes them less than whole (a run of another link version), and its text;
     * hidden while nothing does.
     */
    static final String WARNING = "warning";
    static final String WARNING_TEXT = "warning.text";

    /** The status line, and its slot saying which run is inspected or why none is. */
    static final String STATUS = "status";
    static final String STATUS_RUN = "status.run";

    /** The status line's slot naming the lanes the run's probe does not record, empty while it records them all. */
    static final String STATUS_LANES = "status.lanes";

    /** The status line's slot saying what the lanes could not draw as they should, empty while they can. */
    static final String STATUS_DRAWING = "status.drawing";

    /** The landmark of the details panel's value labelled {@code label}. */
    static String detail(String label) {
        return DETAIL + label.toLowerCase(java.util.Locale.ROOT).replace(' ', '-');
    }

    private Landmarks() {
    }
}

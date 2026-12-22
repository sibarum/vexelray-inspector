package dev.sibarum.inspector.core;

import dev.sibarum.inspector.core.Messages.Row;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A run's rows read as interactions: one per run of a flow, and what belongs to no flow counted by what set it off
 * (vexelray-framework's {@code docs/plans/flows-first.md} §3, FFQ3). Replaced, never changed.
 *
 * <p><b>A run is a cause.</b> A flow's run works in a cause of its own, of kind {@code r}, one source per flow, so an
 * interaction is the rows of one cause and nothing is guessed. These rows say the rest:
 * <ul>
 *   <li>{@code chain <flow>}, {@code begins <id> <run's cause>}: the run began. It is written in the cause that
 *       started it, which is the interaction's {@link Interaction#trigger}.</li>
 *   <li>{@code chain <flow> steps}, {@code <step> <id>}: a step was entered. A step on a ledger is named by its
 *       method. One the coordinator places is named by its place ({@code ask#1}), and the send that follows, on
 *       {@code flow.<flow>.<step>}, names its method. A decision sends nothing, and names its method itself
 *       ({@code decide#1.worth}); a runtime from before 2026-12-22 does not.</li>
 *   <li>A send on a step's topic with no step entered is another item of a stream the run is following
 *       ({@code during}): counted on the step, so that a drag's moves are one line.</li>
 *   <li>{@code chain <flow>}, {@code heard <id> <run's cause>}: a cancel reached the run, since that is the one message
 *       its outer wait takes. A trigger under {@code RESTART} sends one.</li>
 *   <li>{@code chain <flow>}, {@code ends <id>}: the run ended; {@code flow <flow>}, {@code ended <type> <id>} just before
 *       it says with what, by the run's id: a cancelled run ends in the cause of what cut it.</li>
 *   <li>{@code draw.ran} names the causes it showed, so the draws that showed the run's changes are known.</li>
 * </ul>
 *
 * <p>A told step is heard after the run has ended, so rows go on arriving for a run that is over: they are its.
 *
 * @param runs    the newest {@link #KEPT} runs, in the order they began
 * @param outside what is in no run, by source: {@link Outside}
 */
public record Interactions(List<Interaction> runs, Map<String, Outside> outside) {

    /** How many runs are kept. */
    static final int KEPT = 256;

    static final Interactions EMPTY = new Interactions(List.of(), Map.of());

    /** A decision's name when its row does not say its method's. */
    static final String DECISION = "(decision)";

    /** What the type a cancelled run ended with is named by, with why after it (the runtime's {@code Flow.Cancelled}). */
    static final String CANCELLED = "Flow.Cancelled.";

    private static final String CHAIN = "chain ";
    private static final String FLOW = "flow ";
    private static final String STEPS = " steps";
    /** What a chain says of a run, and the flow's own bookkeeping steps: words that are no step of the author's. */
    private static final Set<String> NOT_STEPS = Set.of("begins", "ends", "heard", "cut", "finished", "streams",
            "streamed");
    /** The topics a flow has besides its steps'. */
    private static final Set<String> NOT_STEP_TOPICS = Set.of("answered", "ended", "cancel");

    public Interactions {
        runs = List.copyOf(runs);
        outside = Map.copyOf(outside);
    }

    /**
     * One run of a flow.
     *
     * @param id         the run's number, as its rows give it
     * @param cause      the run's own cause, which its rows carry
     * @param flow       the flow, as its rows name it: its class, and its method after
     * @param trigger    the cause it began in: a click's, a command's, or another run's; empty when it began in none
     * @param fromNanos  when it began
     * @param endedNanos when it ended; -1 while it has not
     * @param outcome    what it ended with, as its row names the type; empty when none did
     * @param cancelled  whether a cancel reached it, as a newer run's does under {@code RESTART}
     * @param steps      the steps it entered, in order
     * @param changes    changes to the GUI made in it, and of those how many laid it out or drew it again
     * @param draws      the draws that showed what it changed, by number ({@code #31})
     * @param rows       how many rows it wrote
     * @param first      its first row, for a click to go to; the row saying it began until it has one of its own
     */
    public record Interaction(long id, String cause, String flow, String trigger, long fromNanos, long endedNanos,
                              String outcome, boolean cancelled, List<Did> steps, int changes, int relaid, int redrawn,
                              List<String> draws, int rows, Row first) {
        public Interaction {
            steps = List.copyOf(steps);
            draws = List.copyOf(draws);
        }

        /** The flow's class and method without its package: {@code ExplorerTools.zoomingIn}. */
        public String name() {
            return shortName(flow);
        }

        /** How long it ran; -1 while it has not ended. */
        public long tookNanos() {
            return endedNanos < 0 ? -1L : endedNanos - fromNanos;
        }
    }

    /**
     * One step of a run.
     *
     * @param name      its method's name, or {@link #DECISION}
     * @param thread    the thread that ran it, as far as the rows say
     * @param atNanos   when the run entered it
     * @param tookNanos until the run went on to its next step or its end, which for a job is its answer and for a tell
     *                  only its sending; -1 while it has not
     * @param times     how often it ran: a stream's items, or 1
     * @param row       the row that says the run entered it, for a click to go to
     */
    public record Did(String name, String thread, long atNanos, long tookNanos, int times, Row row) {

        Did named(String name) {
            return new Did(name, thread, atNanos, tookNanos, times, row);
        }

        Did on(String thread) {
            return new Did(name, thread, atNanos, tookNanos, times, row);
        }

        Did took(long nanos) {
            return new Did(name, thread, atNanos, nanos, times, row);
        }

        Did again() {
            return new Did(name, thread, atNanos, tookNanos, times + 1, row);
        }
    }

    /**
     * What one source of causes set off in no run. A source is an input device, a timer, the frame loop, the
     * automation; or {@code @} and a thread's name, for rows in no cause.
     *
     * @param firings how many times it fired. A firing first seen after a later one of its source is not counted
     * @param began   how many of those began a run, and so are an interaction's trigger
     * @param rows    the rows written in its causes
     */
    public record Outside(long firings, long began, long rows, long newest, long newestBegan) {
        static final Outside NONE = new Outside(0L, 0L, 0L, 0L, 0L);

        /** Its firings that began no run: what of it is not flows. */
        public long alone() {
            return firings - began;
        }
    }

    /**
     * What was outside every flow, in words, a line a source, the most rows first: {@code names} is what the run called
     * its sources. A flow's firings that began a run are not counted, though their rows are. Threads numbered alike
     * ({@code shred-0}, {@code shred-1}) are one line.
     */
    List<Messages.Elsewhere> elsewhere(Map<String, String> names) {
        Map<String, Messages.Elsewhere> said = new HashMap<>();
        outside.forEach((source, o) -> {
            boolean thread = source.startsWith("@");
            String name = thread ? "no cause, on " + source.substring(1).replaceFirst("-\\d+$", "-*")
                    : names.getOrDefault(source, source);
            Messages.Elsewhere one = new Messages.Elsewhere(name, thread ? -1L : o.alone(), o.rows());
            said.merge(name, one, (a, b) -> new Messages.Elsewhere(name, thread ? -1L : a.firings() + b.firings(),
                    a.rows() + b.rows()));
        });
        return said.values().stream().sorted(java.util.Comparator.comparingLong(Messages.Elsewhere::rows).reversed()
                .thenComparing(Messages.Elsewhere::source)).toList();
    }

    /** These with {@code rows} folded on, in their order, leaving out any stamped after {@code upToNanos}. */
    Interactions fold(List<Row> rows, long upToNanos) {
        LinkedHashMap<String, Open> open = new LinkedHashMap<>();
        for (Interaction i : runs) {
            open.put(i.cause(), new Open(i));
        }
        Map<String, Outside> out = new HashMap<>(outside);
        for (Row r : rows) {
            if (r.atNanos() <= upToNanos) {
                row(open, out, r);
            }
        }
        List<Interaction> all = new ArrayList<>(open.size());
        open.values().forEach(o -> all.add(o.closed()));
        return new Interactions(all.subList(Math.max(0, all.size() - KEPT), all.size()), out);
    }

    private static void row(Map<String, Open> open, Map<String, Outside> outside, Row r) {
        if (r.kind().startsWith(CHAIN)) {
            chain(open, outside, r);
        } else if (r.kind().startsWith(FLOW) && r.detail().startsWith("ended ")) {
            ended(open, r);
        }
        for (String shown : Model.shownBy(r)) {
            Open o = open.get(shown);
            if (o != null) {
                o.draws.add(Model.numberOf(r));
            }
        }
        if (isRun(r.cause())) {
            // A run let go, or begun before the first row read, has no interaction to add to; it is not outside one.
            Open o = open.get(r.cause());
            if (o != null) {
                o.row(r);
            }
        } else if (!r.kind().equals(Model.SOURCE)) {
            outside.merge(sourceOf(r), firing(r, Outside.NONE), (was, one) -> firing(r, was));
        }
    }

    /** What a chain says of a run: that it began, that a cancel reached it, or that it ended. */
    private static void chain(Map<String, Open> open, Map<String, Outside> outside, Row r) {
        String[] said = r.detail().split(" ");
        String flow = r.kind().substring(CHAIN.length());
        if (said.length == 3 && said[0].equals("begins") && isRun(said[2])) {
            Open o = new Open(Long.parseLong(said[1]), said[2], flow, r.cause(), r.atNanos(), r);
            open.put(o.cause, o);
            long seq = sequence(r.cause());
            if (seq > 0 && !isRun(r.cause())) {
                outside.merge(sourceOf(r), new Outside(0L, 1L, 0L, 0L, seq), (was, one) -> seq <= was.newestBegan()
                        ? was : new Outside(was.firings(), was.began() + 1, was.rows(), was.newest(), seq));
            }
        } else if (said.length == 3 && said[0].equals("heard")) {
            // On the flow's own chain only a cancel is heard; a wait of the author's is on its steps' chain.
            Open o = open.get(said[2]);
            if (o != null && o.flow.equals(flow)) {
                o.cancelled = true;
            }
        }
    }

    /** What a run ended with, named by its number: its row can be in the cause of what cut it. */
    private static void ended(Map<String, Open> open, Row r) {
        String[] said = r.detail().split(" ");
        String flow = r.kind().substring(FLOW.length());
        for (Open o : open.values()) {
            if (said.length == 3 && said[2].equals(Long.toString(o.id)) && o.flow.equals(flow)) {
                o.outcome = said[1];
                o.cancelled |= said[1].contains(CANCELLED);
            }
        }
    }

    private static Outside firing(Row r, Outside was) {
        long seq = sequence(r.cause());
        boolean fresh = seq > was.newest();
        return new Outside(was.firings() + (fresh ? 1 : 0), was.began(), was.rows() + 1, fresh ? seq : was.newest(),
                was.newestBegan());
    }

    /** What {@code r} is counted under when it is in no run: its cause's source ({@code t07}), or its thread. */
    private static String sourceOf(Row r) {
        String[] parts = r.cause().split("\\.");
        return parts.length == 3 ? parts[1] : "@" + r.thread();
    }

    /** Which firing of its source a cause is; 0 for none, or for a source's own default cause. */
    private static long sequence(String cause) {
        try {
            return cause.isEmpty() ? 0L : Long.parseLong(cause.substring(cause.lastIndexOf('.') + 1), 16);
        } catch (NumberFormatException notACause) {
            return 0L;
        }
    }

    /** A flow's class and method without its package: {@code ExplorerTools.zoomingIn}. */
    static String shortName(String flow) {
        int method = flow.lastIndexOf('.');
        return flow.substring(method < 0 ? 0 : flow.lastIndexOf('.', method - 1) + 1);
    }

    /** Whether {@code cause} is a run's own. */
    static boolean isRun(String cause) {
        int dot = cause.indexOf('.');
        return dot > 0 && dot + 1 < cause.length() && cause.charAt(dot + 1) == 'r';
    }

    /** An interaction while a batch is folded onto it. */
    private static final class Open {
        private final long id;
        private final String cause;
        private final String flow;
        private final String trigger;
        private final long from;
        private long ended = -1L;
        private String outcome = "";
        private Row first;
        private boolean cancelled;
        private final List<Did> steps = new ArrayList<>();
        private int changes;
        private int relaid;
        private int redrawn;
        private final Set<String> draws = new java.util.LinkedHashSet<>();
        private int rows;

        Open(long id, String cause, String flow, String trigger, long from, Row first) {
            this.id = id;
            this.first = first;
            this.cause = cause;
            this.flow = flow;
            this.trigger = trigger;
            this.from = from;
        }

        Open(Interaction i) {
            this(i.id(), i.cause(), i.flow(), i.trigger(), i.fromNanos(), i.first());
            outcome = i.outcome();
            ended = i.endedNanos();
            cancelled = i.cancelled();
            steps.addAll(i.steps());
            changes = i.changes();
            relaid = i.relaid();
            redrawn = i.redrawn();
            draws.addAll(i.draws());
            rows = i.rows();
        }

        Interaction closed() {
            return new Interaction(id, cause, flow, trigger, from, ended, outcome, cancelled, steps, changes, relaid,
                    redrawn, List.copyOf(draws), rows, first);
        }

        /** A row in this run's cause. */
        void row(Row r) {
            if (rows++ == 0) {
                first = r;
            }
            if (r.lane().equals("layout") && r.kind().startsWith("mutation ")) {
                changes++;
                relaid += r.kind().equals("mutation layout") ? 1 : 0;
                redrawn += r.kind().equals("mutation draw") ? 1 : 0;
            } else if (r.kind().equals(CHAIN + flow) || r.kind().equals(CHAIN + flow + STEPS)) {
                step(r, r.kind().endsWith(STEPS));
            } else if (r.kind().equals("send")) {
                String step = stepOf(r, " from ");
                if (step != null) {
                    sent(step, r);
                }
            } else if (r.kind().equals("receive")) {
                String step = stepOf(r, " to ");
                if (step != null) {
                    ranOn(step, r.thread());
                }
            } else if (r.kind().equals("flow." + flow + ".answered") && !steps.isEmpty()) {
                ranOn(steps.getLast().name(), r.thread());
            }
        }

        private void step(Row r, boolean inner) {
            String word = r.detail().substring(0, Math.max(0, r.detail().lastIndexOf(' ')));
            if (word.equals("ends")) {
                left(r.atNanos());
                if (!inner) {
                    ended = r.atNanos();
                }
            } else if (!word.isEmpty() && !NOT_STEPS.contains(word)) {
                left(r.atNanos());
                String name = word.matches("decide#\\d+") ? DECISION : word.substring(word.lastIndexOf('.') + 1);
                steps.add(new Did(name, r.thread(), r.atNanos(), -1L, 1, r));
            }
        }

        /** The step the run is in is over, if it was not already. */
        private void left(long atNanos) {
            if (!steps.isEmpty() && steps.getLast().tookNanos() < 0) {
                Did d = steps.removeLast();
                steps.add(d.took(atNanos - d.atNanos()));
            }
        }

        /** Something was sent to {@code step}: the step just entered, named; or a stream's item. */
        private void sent(String step, Row r) {
            Did last = steps.isEmpty() ? null : steps.getLast();
            if (last != null && isPlace(last.name())) {
                steps.set(steps.size() - 1, last.named(step));
            } else if (last != null && last.name().equals(step)) {
                steps.set(steps.size() - 1, last.again());
            } else {
                steps.add(new Did(step, r.thread(), r.atNanos(), -1L, 1, r));
            }
        }

        /** The newest step {@code name} ran on {@code thread}. */
        private void ranOn(String name, String thread) {
            for (int i = steps.size() - 1; i >= 0; i--) {
                Did d = steps.get(i);
                if (d.name().equals(name)) {
                    steps.set(i, d.on(thread));
                    return;
                }
            }
        }

        /** The step whose topic a send or a receive names, before {@code then}; null when it is no step's of this flow. */
        private String stepOf(Row r, String then) {
            int end = r.detail().indexOf(then);
            String prefix = "flow." + flow + ".";
            if (end < 0 || !r.detail().startsWith(prefix)) {
                return null;
            }
            String step = r.detail().substring(prefix.length(), end);
            return NOT_STEP_TOPICS.contains(step) ? null : step;
        }

        /** Whether {@code name} is a place's and not yet a method's: {@code ask#1}, {@code tell#2}, {@code work#3}. */
        private static boolean isPlace(String name) {
            return name.matches("(ask|tell|work)#\\d+");
        }
    }
}

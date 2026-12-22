<p align="center">
  <img src="vexelray-inspector-gui/src/main/rc/vexelray-inspector.svg" width="96" alt="The Inspector's mark: a large gear meshed with a small one">
</p>

<h1 align="center">VexelRay Inspector</h1>

<p align="center"><b>Cause and effect, for applications that run on many clocks at once.</b></p>

---

A VexelRay application is a busy place. Input is taken the moment it arrives, logic runs in ticks on a lane of its
own, drawing is held to the display's rate and waits on the GPU, and slow work goes off to jobs that answer in no
particular order. Every one of those is strictly timed, and none of them waits for the others. From the outside, it
looks like chaos.

The Inspector is a window into it. It attaches to a running application, or launches one, or plays a recording back,
and lays out everything that happened as **one timeline of cause and effect**: each pass of the main loop, each tick,
each message, each draw and what the GPU made it wait for, on a shared time axis that can be paused, stepped and
rewound. Click an event and the path that led to it lights up across every panel. Select a stretch and every panel
counts it. Go back ten seconds and every panel shows exactly what it showed then, because it is recomputed from the
rows rather than remembered.

It is a developer tool, and it does not apologise for it. It also does not look like one that was built on a
Friday afternoon: it glides rather than jumps, its text is sharp at any size, and it carries a light look and a dark
one.

## Where it came from

The first Inspector was written for VexelRay 0.1, in October 2026, and it was drawn as clockwork: a balance wheel
that swung once per frame, the message bus as beads on a circuit, a clock that bent time so a burst could be followed.
It was handsome. It was also guessing.

0.1 had one main loop that took input, called the application's handlers, drew and presented, and its bus could not
say who had sent a message or who had received it. Its notes from those weeks are a list of things the Inspector
could not know: *nothing at runtime says who sent a message or who received it* (FN-6), *the bus cannot say who
receives a message* (FN-7), *a publish names its thread, not its sender* (FN-8), *a handler call is not a message*
(FN-11), *the pools say nothing of their own work* (FN-15). It worked around them with a stand-in table, written by
hand from a survey of the source, mapping each topic to the part that probably received it. A topic missing from the
table was drawn with a `?` for its receiver. Twelve days and three versions of the bus view later (beads, then a
circuit, then a component graph), that `?` was still there. You cannot draw cause and effect over a system that does not know its own causes.

VexelRay 0.2 took the loop apart and put it back together on messages. Every part (a component, a view, a job, a
source) talks to the others by messages and nothing else, and every send is a constructor parameter the annotation
processor can see. The graph of who sends what to whom stopped being a guess and became a compile-time fact, written
into the application and handed to anyone who asks for it. The Inspector was rebuilt from nothing on that model: the
design was ruled on 30 October, and eight milestones (the live timeline, the declared graph, a click's path, the rows
panel, per-clock thread ledgers, replay) were done by 3 November. `git log` tells both halves of that story. The
0.1 history is still there, under the `v0.1.x` tags, for anyone who wants to read the attempt that ran out of things
it could know.

The message model was not chosen for the Inspector. It is what made the Inspector possible, and it gives three things
at once:

- **Freedom to place work.** A part that only hears and sends messages does not care which thread it runs on. The
  framework puts logic on its own lane, views on the GUI thread, jobs on the offload lane and sources on threads of
  their own, and it can move them (`--logic=main` runs logic on the main thread) without a line of the application
  changing. There is no lock anywhere in this application.
- **A hand for automation.** `ottermate` (vexelray-gui's `docs/guides/ottermate.md`) drives a VexelRay application
  the way a person does, because a key, a click or a menu item is a message, and a message injected over the
  automation socket is the same message a person would have caused. The Inspector shows injected input dimmed beside
  the real thing. A run can even replay: the same input messages produce the same widget writes.
- **A conduit for the debug port.** Because every semantically meaningful event already crosses the bus as a typed,
  immutable record, the diagnostics socket can see all of it: every write, every delivery, every tick and every draw,
  with its sender, its receivers and its time on the machine's monotonic clock. The Inspector does not instrument the
  application. It listens to what the application was already saying.

The Inspector itself is not a brilliant application. It is about eleven thousand lines of panels over a tape of rows. What
it proves is that the architecture underneath it holds: it is cross-platform (Windows and Linux, from one source),
it runs smoothly, it compromises nothing the stack's rules ask for, and it costs very little to carry.

## What it costs

The release executable is one file of 58 MB, with no runtime to install beside it. GraalVM's build report
(`NATIVE_IMAGE_OPTIONS="--emit build-report"` on a native build) says where it goes, measured 2026-11-17:

| What | Size | Share |
| --- | ---: | ---: |
| The JDK and the Native Image runtime (code) | 15.4 MB | 27 % |
| The font atlases: three MSDF faces, about 8,700 glyphs | 9.2 MB | 16 % |
| The VexelRay stack: framework, GUI, Vulkan, input, bus (code) | 9.3 MB | 16 % |
| The stack's shaders (SPIR-V) and icons | 2.5 MB | 4 % |
| The Inspector itself (code) | 1.2 MB | 2 % |
| Metadata, strings, class data and the rest of the heap, shared by all of the above | 20.5 MB | 35 % |

The biggest line is the platform, which nobody sensible rewrites. The next is the text, and that is a choice made on
purpose: every glyph is a multi-channel signed distance field, so text is drawn sharp at any size, and the whole window
can be zoomed at any moment, instantly, without a blurry frame or a re-layout stall. That is an accessibility feature,
and one desktop applications ignore far too often.

The whole framework, every lane, the bus, the processor's generated wiring, the Vulkan renderer and its shaders,
comes to about 12 MB of code and shaders, and perhaps 15 MB with its share of the metadata. For a yardstick, adding everyday Chinese (the 6,763 hanzi of GB2312) to the sans and mono faces,
at the size per glyph the atlases have now, would add about 16 MB. The cost of the architecture is on par with
adding East Asian language support, which seems a fair benchmark.

## Run it

From this folder, the parent of the two modules:

```
mvn compile exec:exec
```

`exec:exec` rather than `exec:java`, so native access can be enabled for Panama FFM. The window comes up where you
last left it, at 1180x720 the first time.

It inspects another VexelRay application, which has to be running with its link open. **That is the one setting**:
start it with `--automation=0` (for one built from this template, `mvn compile exec:exec -Dautomation=0`), or choose
*Restart in debug mode* from its title bar's plug. A run that opens the diagnostics socket at launch records every lane
the Inspector reads, traced, whatever its `-Dprobe` settings say. Until one is running, the status line says so, and
the Inspector looks again every two seconds.

**Which one.** By itself it attaches to the newest, and when that one goes away, to the next newest. The picker in
the title bar names what is inspected (the status line says from where), and lists every application running with its link: one
chosen there is kept, and when it goes away its lanes stay to step through until another is chosen. Detach stops
inspecting and keeps the lanes. Three settings choose at launch instead:

```
--attach=<name|pid:n>          # that run, waited for until it is running (a name as `ottermate list` shows it)
--launch="<command>"           # start the command with its automation on, and inspect it; it ends with the Inspector
--replay=<csv>                 # play a probe recording (-Dprobe.format=csv) back at its recorded pace
```

`--launch` takes the whole command as one value, quoted, since no option takes the rest of the line
([FN-13](docs/framework-notes.md)); on Windows a Maven command is `mvn.cmd`. Through `mvn exec:exec` the settings go
in `-Dapp.args`, which suits `--attach` and `--replay`; a command with spaces is easier given to the Inspector started
with `java` directly.

**Same link version, nothing missing.** The application says its link's version when the stream opens
(`InspectorLink.VERSION`). When it is not this Inspector's, a chip with the caution mark stands in the title bar for as
long as it is attached, saying what may be missing and whether to rebuild the application or upgrade the Inspector.

```
mvn compile exec:exec -Dapp.args=120                      # 120 frames and quit
mvn compile exec:exec -Dautomation=0                      # a driving socket on a free port (see Taking a screenshot)
mvn test                                                  # the bench, and the real tree headless
```

## Using it

Over the lanes, a strip of four figures most people know a program by, counted over the same second (or stretch
selected) as the readouts, and rewound with them: **FPS**, the draws a second; **Frame time**, from one present to the
next, median and 95th percentile (a dash with fewer than two draws, since an idle application draws nothing); and how
much of the time the **Main thread** spent in its loop's passes and the **Logic** in its ticks. Then the run's process,
read from outside by its pid four times a second (Windows and Linux): its **CPU**, as a share of every core as a task
manager shows it and in cores, and its **Memory**, how much of it is in RAM, with the machine's RAM in use. A
recording carries no readings, so those two say "not read". On Windows the CPU figure is good to a few percent of one
core, as Windows accounts it in 15.6 ms ticks (framework-notes FN-25).

The window shows six lanes on one time axis, ten seconds across at first, the details of the cursor under them, and a
line of readouts:

| Lane | Shows |
| --- | --- |
| **Input** | each time the application took input from a device; input an automation verb injected, dimmed |
| **Main thread** | each pass of the main loop, from when it started to when it ended |
| **Logic** | each tick of the logic lane (empty under `--logic=main`, framework-notes FN-8) |
| **Messages** | each message published on the bus, as a moment on the thread that published it; not the bus's own bookkeeping |
| **Drawing** | each draw, from recording to present; a draw held for the ceiling (faint) or for the GPU (caution) |
| **GPU** | what the presenter waited on: the fence, the DXGI waitable, a swapchain image |

Under the lanes, **Interactions** lists the runs of the application's flows, newest first: when each began, what set it
off, its steps, how long it took, what it ended with, and the draw that showed it. A click on one puts the cursor there
and shows its steps under the list, each with its thread and its time; a click on a step puts the cursor on that step's
row, with the rows around it in Events. The list is eight at a time, the page the cursor is in, so a click moves
nothing in it. An interaction is shown whole even when the cursor is before its end, and one that began after the
cursor is faint. **Outside any flow** is everything else, one line a source, or a thread for rows in no cause.

The details panel says what the inspected run's clock said at the cursor, as local time of day (as the application's
log has it) and as UTC (as its probe's rows have it), and how far into the run that is; on an event, what it was, its
thread, and for a message its type. From, To and Transport say what they can: the publishing thread, and that the
receivers and how the message travelled are not recorded yet (framework-notes FN-10).

The readouts count the second before the cursor: draws, draws held by reason, ticks and their median, 95th
percentile and longest, and the rows the link lost. Shift and a drag across the lanes selects a stretch instead: it
pauses, washes the stretch across every lane, puts the cursor at its later end, and the readouts count it, each count
with its rate and the rows lost inside it; the topics table counts what was written and delivered within it, each rate
over its length, and says so over the table; and the threads panel sums each clock's whole turns inside it ("487
passes"), each state's share of their length, their wakes, and the longest wake to run. All three keep counting the
stretch while the cursor moves, until Escape lets it go or the lanes follow the present again. At the readouts line's
right end, a button each goes to the stretch's longest main-thread pass, logic tick and draw (the draw whose recording
took longest, as the readouts' max), keeping the stretch selected. A stretch is measured on the lanes as they come to
rest, so one dragged while they still glide from a pause ends where it is seen to. Only what the tape keeps can be
selected, so a drag past the newest row stops at it. A lane the run does not record, which only a run of another link
version can leave out, has its name dimmed and the status line names it (framework-notes FN-9). While rows are
arriving the lanes follow the present at their right edge; when the application goes away they stop where they were,
and the status line says what happened.

| Key | Does |
| --- | --- |
| Space | pause: the lanes slow to a stop; paused, follow the present again, catching up with it |
| The pause button in any window's title bar | as Space; every window's shows a pause mark while following and a play mark while paused, however it was paused |
| Left / Right | step the cursor onto the focused lane's previous or next event (pausing first if following) |
| Shift+Left / Shift+Right | step the cursor back or forward a tenth of what the lanes span |
| Up / Down | step the cursor onto the previous or next row, in order of time (pausing first if following); the rows panel and the details show it |
| = / - | zoom in or out about the right edge: half or twice the time across, from 10 ms to a minute |
| Click a lane | focus it (its name brightens and its band is outlined with a soft glow), and put the cursor on its event nearest the click, or where it was clicked if none is near |
| Click a row | put the cursor on that row of the rows panel |
| Shift+drag on the lanes | select the stretch dragged over, for the readouts to count |
| Escape | let the stretch selected go |
| Shift+click / Ctrl+click a row | choose a range of rows, or one more or fewer, in any table, to copy; in the rows panel the cursor stays where it is |
| Ctrl+C, or Copy on a row's right-click menu | copy the chosen rows of the table last clicked as CSV, its column titles first |
| Ctrl+E, or Export frame on the Cursor card | save the frame the cursor is in to a CSV file, pausing first if following |

What is copied is what the table shows, a cell a field. The rows panel's rows can be chosen among the eleven it
shows, and the choice is kept until the cursor moves.

**Export frame** saves one CSV file, a section a panel as of the cursor, each its title on a line of its own, then its
header line, then a blank line: the frame (its number, the cursor's time, the stretch selected), the details, the
readouts, the path, the threads, the topics, the rows around the cursor, and every row of the cursor's frame, the main
loop's pass its rows number (the event's the cursor is on, or its row's, or else the newest row's at or before it).
Lengths are milliseconds and moments are milliseconds from the cursor and seconds into the run, each named in its
header; a figure the rows could not fill is blank. A name typed with no extension gets `.csv`, and the status line
says where it was saved or why it was not.

Paused, the cursor is a line across the lanes, and the readouts show the run as it was at the cursor; the status line
says where it is, counted from the run's first row. The lanes stay where they are while the cursor is in view: a click
leaves it where it was clicked, and a step or a zoom moves only the line until it would leave the window, when the
lanes glide to put it in the middle. Space pauses with the cursor at the right edge, where the present was. On an
event, it is drawn over the others in the text's colour, and the status line says what it was, how long it took and
when it ended. Each event is drawn as long as it took, with a pixel-wide line at its end so that one far shorter than
a pixel still shows; zoom in and a busy stretch opens up into separate events. Each stands on its band's floor as tall
as the log of how long it took, from a sliver at 0.1 ms or less to the band's whole height at a second or more, so a
storm of short events is a low comb and one long blocking event a tall slab at any zoom. The last minute is kept, and
stepping stops at either end of it. Rows go on arriving and being kept while paused.

Nothing on the lane jumps: every change of where it is going or how much it spans, a key held down included, glides
there with no corner in its speed or in any derivative of it, and lands exactly (design.md 9.8). Under the system's
reduced-motion setting it goes straight there. Hovering an event shows nothing yet (framework-notes FN-7). Choosing
which application to inspect, and the Sequence mode, are R1's later slices.

## Automation

VexelRay Inspector can be driven and read from outside, by a script, a macro or an agent, through the framework's two
loopback sockets: **remote control** (the keys, clicks and reads a person has) and **diagnostics** (the flight
recorder, the log, the Inspector). Both are in every build, the release one too, and both start off.

- **Switched on by hand**: the plug in the title bar opens the switches, one per socket, each with a port (blank for
  a free one).
- **Switched on at launch**, for an agent that means to: `--automation=0` (both, on a free port),
  `--automation.control=<port>`, `--automation.diagnostics=<port>`, or `VEXELRAY_AUTOMATION=0` in the environment.
- **Not there at all**: `--automation.available=none` (or `control`, or `diagnostics`), or
  `VEXELRAY_AUTOMATION_AVAILABLE` in the environment. A socket that is not available cannot be switched on by
  anything, and with neither available the plug is gone.

Whatever turned it on, **the plug's lamps say what each socket is doing**, remote control's (red) left of the plug and
diagnostics' (blue) right:

| Lamp | Means |
| --- | --- |
| none | off, and nothing has connected to it this session |
| ring | open, and nothing has connected yet |
| filled ring | open, and something is connected now |
| ring with a grey dot | open; something was connected and has gone |
| grey dot | off, after something had connected to it this session |

The plug's tooltip and the switches' window say the same in words, with the port and how many are connected.

### Taking a screenshot

Screenshots are `ottermate`'s, and only its: it photographs the running window on the application's own device, so
the picture is right about content as well as chrome. There is no `--capture` flag in this project on purpose.

```
ottermate shot out.png --launch mvn compile exec:exec -Dautomation=0
```

Say what the picture is *of* with options, and `ottermate` sets it first and stops if it cannot. Everything before
`--launch` is ottermate's; everything after it is the application's command line (on Windows, `mvn.cmd`):

```
ottermate --zoom 1.5 --dpi 2 --size 1600x900 shot big.png --launch ...   # pixels
ottermate --size 36emx20em shot smallest.png --launch ...                # the minimum, in em
```

The landmarks in `Landmarks.java` are the names a script uses: `await status.run Inspecting` waits for the first rows
of an attached run, `lanes` is the box the lanes are drawn in, `details` the panel under it with a landmark per value
(`detail.clock-time`, `detail.schema`, ...), and `readouts` the line of numbers. `ottermate help` lists every verb.

## A native executable

Two builds, made with GraalVM native-image (a GraalVM JDK as `JAVA_HOME`, and Visual Studio with the "Desktop
development with C++" workload):

```
native-build.cmd -Pnative-release package -DskipTests   # vexelray-inspector-gui/target/vexelray-inspector.exe        what ships: no console
native-build.cmd -Pnative package -DskipTests           # vexelray-inspector-gui/target/vexelray-inspector-debug.exe  a console: prints the automation port line
```

Both carry the automation sockets, off until asked for ([Automation](#automation)), so ottermate can drive either.

On Linux there is one build, with no console subsystem or icon step to choose, and plain `mvn`:

```
mvn -Pnative-linux package -DskipTests                  # vexelray-inspector-gui/target-linux/vexelray-inspector
```

`native-build.cmd` is `mvn` inside a Visual Studio developer environment: native-image needs the MSVC `link.exe` and
the icon step needs `rc.exe`, and neither is on `PATH` in a plain shell. Under Git Bash it is worse, since coreutils'
own `link.exe` comes first. The script finds `vcvars64.bat` with `vswhere`, loads it, and runs `mvn` with the
arguments it was given (`./native-build.cmd ...` from Git Bash). Plain `mvn` works too from a developer prompt; from
anywhere else the icon step stops and says to use the script.

This program's own native-image metadata is `vexelray-inspector-gui/src/main/resources/META-INF/native-image/.../reachability-metadata.json`,
and it is short because almost nothing is this program's: the libraries register their own, and the processor
registers the icon. If a native run fails on something the JVM run did not (a `Missing...RegistrationError`), run it
on a JVM under `-agentlib:native-image-agent=config-output-dir=...`, do the thing that failed, and add
only the entries that name this program.

## How it is put together

Four modules under this folder: `-core` and `-gui`, split where the dependency edge falls, and one per OS,
`vexelray-inspector-windows` and `-linux`, which answer `-core`'s `ProcessMeters` (reading the inspected process from
outside, by its pid) and are found through `ServiceLoader`, put on the class path by `-gui`'s OS-activated profile.

There are five kinds of part, and they never hold each other: **components** (logic, reached only by messages: the bench runs on the framework's logic lane), **views**
(presentation, run on the GUI thread in each frame, `@View`), **jobs** (slow work on the offload lane, a request in
and a reply out), **sources** (something that keeps producing from outside for as long as it runs, on a thread of its
own), and **recipes** (a part built once and handed to whoever takes it). The parts talk by messages, and every
message is in one file. Read these in this order.

**`vexelray-inspector-core`, the controller.** It builds against no widget, so its tests need no window.

| File | What belongs in it |
| --- | --- |
| `Messages.java` | **every message the parts send each other**, grouped by who sends it to whom, each record beside its topic. A record crosses as itself, so it holds only immutable values; a list it holds is copied in its constructor. Every time in it is on the machine's monotonic clock. |
| `Bench.java` | **the controller**: which run is inspected, what has been read of it, and the model the panels show, as declared steps on one immutable state, held by a ledger. Each message it hears runs one step, and each step that changes what is shown publishes the `Timeline` the view draws, as of the cursor. |
| `Model.java` | what the panels show at one moment, and `fold`, the one pure function that moves it on by some rows. A new lane or readout is a field here. |
| `Interactions.java` | the runs of flows, folded from a run's rows by their causes, and what was outside every one, by source. Pure; a field of the model, so it rewinds with the cursor. |
| `Tape.java` | the last minute's rows, a second at a time beside a checkpoint of the model: the model as of any moment is recomputed from it by the same `fold`. It also says the rows around a moment, in order of time then sequence, and the row next to one, for the rows panel and Up and Down. And the rows near a moment, or since one read back from the newest, for the ledger. |
| `ClockLedger.java` | the ledger per clock, for the threads panel: each clock's turn a moment is in, cut by its thread's rows into working, waiting, resting and unaccounted, with recording on its own. A pure function of the rows. |
| `Appended.java` | the immutable list the lanes and the tape's seconds are kept in: a batch adds to it without copying what it holds, so a fold costs about its own rows. |
| `Declared.java` | what a run declares about its messages: its bus graph, version 2 ([bus-graph.md](docs/bus-graph.md)), read from the row `LinkRows` adds on attaching. |
| `ListRuns.java` | the job that reads the discovery folder: which applications are running with a link, this one left out. |
| `Rerun.java` | Run again (R6): a component apart from the bench, which keeps which run is attached from the run panel, asks it to replay when the button is pressed, and turns its answer into the replay panel's report. A pure `report` reads the answer. |
| `AskReplay.java` | the job that asks a run to `replay` over a connection of its own to its link, and replies with what it answered. |
| `LinkRows.java` | the source that reads one run's rows over its link for as long as it is attached, setting each row on the machine's clock as it crosses. |
| `RecordingRows.java` | the source that plays a probe recording back at its recorded pace, its rows sent as a run's, on the machine's clock as of when it started. |
| `Child.java` | the source that starts `--launch`'s command with its automation on and a recording kept for Run again, logs its output, chooses it once its discovery file appears, and ends it when stopped. |
| `Csv.java` | text as comma-separated values, a header line first: what a table's chosen rows are copied as. Pure. |
| `FrameCsv.java` | Export frame's file: a section a panel as of the cursor, and the rows of the cursor's frame. Pure; the bench's step builds it when the picker answers. |
| `SaveExport.java` | the job that writes an exported frame where the person picked, beside first and then moved into place. |
| `Durations.java` | a probe row's duration (`51.68ms`) read back into nanoseconds: a pure function a step may call. |
| `Core.java` | the list of this module's components, jobs and sources. The processor compiling `-gui` sees only `-gui`'s sources, so this list, named among `InspectorApp`'s starters, is how the wiring hears of them. A new part goes on it. |

**`vexelray-inspector-gui`, the view and the framework integration.**

| File | What belongs in it |
| --- | --- |
| `Recipes.java` | **what this module builds.** One `@Provides` method per part; `InspectorAppWiring`, which builds them and the components, jobs and sources in order, is generated while it compiles. A part's phase is the latest phase of anything it takes, so there is none to declare. |
| `View.java` | **the view**, a `@View`: told the bench's `Timeline`, it builds the lanes' picture; asked by every frame (`@Draw`), it slides the lanes to where the motion has it now. Its keys come to it and go on to the bench as `Pause` and `Step`, with the moment the lanes would rest at, which only it knows, and which lane is focused. Told the `Readouts`, it writes their line; told the `Flows`, the topics table's cells and the graph's picture; told the `RowsAround`, the rows panel, the cursor's row in the accent; told the `Traced`, the path of the event the cursor is on, it marks that path in all three. Up and Down go to the bench as `StepRow`, a click on a row as `GoToRow`. It decides nothing. |
| `Diagram.java` | the graph panel's picture: the declared parts in tiers by where they run, an arrow a pair of parts, faint until a message crosses it, and the arrows a selected event's path crossed in the path's colour; a lit arrow says its topics, what its sender writes on them a second and how long ago it last did. Pure, so a test reads it as marks. |
| `Dots.java` | the dots on the graph's arrows, one a message from the timeline's Messages lane, put on its arrow by its type and its sender (the event's `From`), leaving the sender when it was written and landing a second later, so they show what was on its way at the lanes' right edge, or at the cursor when stopped. Messages closer than a dot's width on one arrow share a dot. Laid out in the told half (`Dots.Pool`, a floating node a dot; `Dots.trips`, pure) and placed by `View`'s and `GraphView`'s `@Draw` (`Dots.place`), which allocates nothing. |
| `GraphWindow.java`, `GraphView.java`, `GraphLens.java` | **the graph window**: the graph panel's picture with a window to itself, opened by the panel's button or G. A satellite declared in `Recipes`, and a `@View` of its own that draws the same `TopicsAt` and `Traced` the panel does, so the two never disagree. The wheel or a pinch zooms about the pointer, a drag moves it, a double-click fits it; zoomed, the graph is laid out over a larger area rather than drawn larger, so the parts spread apart and the text keeps its size (`GraphLens`, pure). |
| `PanelWindow.java`, `CursorWindow.java`, `TopicsWindow.java`, `ReplayWindow.java`, `EventsWindow.java` and their `*View.java` | **the pop-out windows**: the dashboard has one scrollbar, the page's, so a card whose contents could outgrow it (Cursor, Topics, Run again) shows what fits and opens all of it here from the pop-out button at its heading. The Events window is a longer stretch of the recording rather than all of it: 200 events around the cursor (the newest while following the present), which Earlier and Later page through and Back to the cursor returns. Each is a satellite declared in `Recipes` with a `@View` of its own that hears the same messages as its card, so the two never disagree. `DetailsList`, `Topics` and `Places` are the parts each card and its window build alike. |
| `Glide.java` | **how the timeline moves**: smooth paths of time, and handovers between them that are smooth in every derivative and land exactly. Pure functions; its constants were set by eye, and say why. |
| `Keys.java` | what a key chord sends the view. |
| `Ui.java` | the window: the title bar, the timeline's lanes, the details, rows and threads panels, the replay panel, the graph and topics panels and the status line. Holds no state; it shows what the view hands it. |

`Inspector.java` is the entry point and the constants, and nothing else. The application edge — input, the
clipboard, window memory, the clock, the frame loop with its wakes and its pacing, the dialogs, the command line and
the shutdown order — is `vexelray-framework`'s. `Look.java`, `Type.java` and `Landmarks.java` are the three
vocabularies: colour, size, and the names an automation script is allowed to depend on.

### Phases

A phase is a **correctness** constraint rather than a scheduling detail, and having them as a type is what makes the
constraints structural instead of remembered:

| phase | what exists by then |
| --- | --- |
| `CONFIG` | the settings store and the look — values, before there is a `Gui` to apply them to |
| `MODEL` | what the application knows, before there is anything to draw it with |
| `GUI` | the `Gui` and the clock; the theme applied and the zoom range set, before the first widget |
| `TREE` | the widgets: the first phase a part is handed the `Gui`, so anything taking it lands here. Buildable with no window, which is what lets a test build it with no GPU |
| `WINDOW` | the device and the window handle. Main-thread from here on |
| `ATTACH` | anything that needed the handle: chrome controls, the close gate, the driving socket |

Open `vexelray-inspector-gui/target/generated-sources/annotations/.../InspectorAppWiring.java` after a build to see which part landed where.

### Threading, in one paragraph

The GUI loop runs on the main thread, which owns Vulkan, the window and present, and nothing of this application's
runs there but the view, which is presentation and nothing else (threading.md, T7.4 and T7.6). The bench runs on the
framework's logic lane and the view on the GUI thread, in each frame's widget tick; each handles one message at a
time and owns its state outright, so there is no lock anywhere in the application. The bench's state is changed only
by its declared steps, which the processor reads: a step that touches the disk, waits or reaches outside itself does
not compile. Reading the discovery folder is a job on the offload lane, and reading a run's link is a source on a
thread of its own, so neither a slow disk nor a quiet link ever holds a frame.

Two things follow from messages, and both are written where they bite. **One sender's messages to one receiver keep
their order**: one run's batches reach the bench in the order the link sent them, because one thread sends them.
**Jobs are in no order at all**: so the bench decides from each `Runs` as it comes, and a late one changes nothing once
a run is attached. The processor checks every message it can see: a mailbox's payload is deeply immutable, a topic
carries one type, and no cycle of sends can block.

### The live timeline

The one thing on screen that moves, and the frame contract's first application witness (vexelray-gui's
`docs/plans/frame-contract.md`). **Told builds, asked chooses**: when the bench's `Timeline` arrives, the view builds
the lane's picture and decides the motion: following the present, or stopping somewhere, reached by a handover from
whatever motion is in progress (`Glide`). Its one state field, a `Strip`, holds the picture's edge moment and the
motion. On every frame, the view's `@Draw` method works out where the motion puts the lane's right edge at the frame's
present and slides the lane by how far that is from the picture's edge, and asks for the next frame while anything
moves. The draw reads only its state and the frame and allocates nothing, which the processor checks. Both ends are on
the machine's monotonic clock: the link says where the run's rows count from, `LinkRows` adds it, and the frame's
`monoNanos` is the same clock. When the lane has come to rest nothing is due, so it draws nothing, and
`ottermate settle` succeeds only then: while it follows a live run, press Space first, or wait with `await` instead.

**No jumps** (design.md 9.8). A handover mixes the speed of the old motion into the new one by a step that is smooth
in every derivative and flat in all of them at both ends, and mixes in the remaining distance by the same step, so it
starts with no corner, lands exactly, and a pause, which stops where the lane would coast to, never goes back. A
handover interrupted is the motion the next one starts from. `GlideTest` samples a motion through five interruptions
and holds that neither speed nor acceleration jumps. The keys go to the view before the bench, because the moment a
pause stops at is where the lane comes to rest, which only the view knows.

### Rewinding

Time is a parameter of what is shown (design.md section 8). The bench folds each batch onto its live `Model` and keeps
it on the `Tape`, with a checkpoint every second, and the model as of any moment is that second's checkpoint with its
rows up to the moment folded on, by the same `fold`: exactly what it was then, which `BenchTest` holds for every
moment of a run crossing many checkpoints. The lanes show every event kept and put the cursor at their right edge, so
that at rest they show the run as of the cursor and while they glide they show what they pass. The readouts are
computed from the model as of the cursor, so they rewind with it.

## The icon

`vexelray-inspector-gui/src/main/rc/vexelray-inspector.ico` is the application's mark, and it is one file read three
ways: the window and its taskbar button wear it (`@VexelApp(icon = Inspector.ICON)`; the pom puts it on the class
path), and so does the title bar the framework draws; the `.exe` links it (`src/main/rc/vexelray-inspector.rc`), and
so Explorer, a shortcut and a pinned button show it too. It is "Movement" from the suite canvas's Inspector board, a
large gear meshed with a small one, and its source is `vexelray-inspector.svg` beside it (`-light.svg` for light
taskbars). While the window is hidden or the program runs in the background it wears
`vexelray-inspector-background.ico` instead, the same mark at 60 % ringed by a dashed lime rim, drawn from
`vexelray-inspector-background[-24|-16].svg`; the framework finds it by name.

The title bar's wordmark is "Movement" too, from the wordmark board: INSPECT and R in Cinzel's capitals with the O cut
as the icon's gear. `src/main/rc/wordmark.svg` is the letters traced from the font, so the font is not carried, and the
build makes it `/wordmark.sdgb`, an SDG the bar inks (`Wordmark`).

A second window — a viewer, a settings window — wears the window mark, on the taskbar and in its title bar, with
nothing to write: declare it in a recipe with `windows.named(...)`, and the framework builds its tree and claims it
wearing `shell.windowMark()`. That mark is this same one unless a `vexelray-inspector-window.ico` sits beside it,
which is then found by name and registered for the native image with the mark. The VexelRay suite's applications ship
one: a band of the application's colour over its glyph, so a second window reads as its own and is still told apart
from the main one.

To change it, edit the 64x64 SVG and render it at every size Windows asks for, 16 to 256 px, into that `.ico` —
`vex-suite-common`'s `tools/Ico.java` does exactly this, from each size's own rasterisation rather than shrinking the
largest (its class path needs imagelib's wrapper, `-api` and `-windows` jars). Replace the file, and the window and the
executable change together. An `.ico` or `.png` that is missing is a compile error; one that does not decode costs the
window its mark, logged, and nothing else.

Run from `mvn exec:exec`, the process is `java.exe`, so the window and its taskbar button wear the mark but Windows
groups the button with other Java programs, and pinning it pins Java. The native executable has neither problem.

## The stack

Everything below is installed locally rather than downloaded, so `mvn install` in each of those projects has to have
happened at least once. If the build cannot resolve them, that is why.

| what | why it is here |
| --- | --- |
| `vexelray-framework-api`, `vexelray-gui-core` | all `-core` builds against: the framework's annotations, and the values (a span, a colour, the settings store) and the bus that are safe from any thread |
| `vexelray-framework-shell`, `-automation`, `-processor` | the application edge, the driving socket, and the processor that checks both modules and writes the wiring |
| `vexelray-gui-widget` | the widgets: `Tabs`, `TreeView`, `TextField`, `SplitPane`, `StatusBar`, `Cues` |
| `vexelray-gui-krono` | the clock: every transition and cue |
| `vexelray-gui-automation` | driving the running app the way a person does — a debugging instrument |
| `tactroller-atchung` | keyboard and pointer input onto an atchung bus (brings `atchung-core`) |
| `tactroller-clipboard` | the OS clipboard, with no input-subsystem coupling |
| `vexelray-os-*`, `tactroller-*` | picked by an OS-activated profile; exactly one activates |

## Logging

The framework configures logging for you, before anything else runs, and the defaults follow what kind of run it is:

| Run | Console | File |
| --- | --- | --- |
| a test | warnings | none |
| from your checkout (`mvn exec:exec`) | info | `vexelray-inspector-gui/target/logs/vexelray-inspector.log`, debug |
| driven by `ottermate` or `-Dautomation` | debug | `…/vexelray-inspector.log`, **trace**, with a probe trace beside it |
| a native image | warnings | `~/.vexelray-inspector/logs/vexelray-inspector.log`, info |

Write to it with a logger, not `System.out` — the jobs do, as `vexelray-inspector.files`:

```java
private static final Log LOG = Log.of("vexelray-inspector.files");   // sibarum.probe.Log
LOG.warn("could not save {}", path, exception);               // the exception goes last; its stack reaches the file
```

`--log=debug` (or `off`) changes the level for one launch, and `-Dlog.level.vexelray-inspector.files=trace` raises one
logger. Levels, settings and the rules for what belongs at which level are in `atchung/docs/logging.md`.

## The three documents

`docs/framework-notes.md` and `docs/TODO.md` are meant to be filled in as you go. See the note at the top of the first
one — it is the more important of the two. `docs/retrospective.md` is filled in at the end of each milestone: the pass
over the notes that looks for what they have in common, and the one the framework reads first. `docs/design.md` is
the 0.2 design, every decision in it ruled, and [`docs/bus-graph.md`](docs/bus-graph.md) the contract the graph panel
reads.

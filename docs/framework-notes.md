# Framework notes

Findings about VexelRay, vexelray-gui, Kronometer, tactroller and atchung that came out of building
**VexelRay Inspector** — things the framework does not have, does not document, or does in a way that cost time to
discover.

**Why this file exists.** An application built on a framework is the only place its gaps are visible, and they
are visible exactly once: at the moment they are worked around. A workaround with no note beside it becomes a
piece of application code nobody can tell from a design decision, and the framework never hears about it. So
the rule is to write the note *when the workaround is written*, not in a retrospective, and to write down what
was measured rather than what was assumed.

**Before writing a workaround, ask whether it is a component.** If the answer is "every project on this
framework will write these same four calls" — that is a finding, and the fix belongs upstream. Say so here
with that framing, so the [retrospective](retrospective.md) at the end of the milestone has a candidate rather than a
complaint.

## How to write one

    ## FN-1 · One line saying what is missing 🔬
    
    What was wanted, what the framework offers instead, and what was done about it.
    Then: what it costs, and what the framework could do about it.

The markers are a filter, not decoration:

| | |
| --- | --- |
| 🔬 | a framework gap — something upstream could fix |
| 💡 | an idea, not yet a finding |
| 📋 | carried over: needs re-verifying against a newer build before it is repeated |

## Findings

## FN-1 · A frame's present was logical time, which nothing outside the process shares 🔬 (fixed upstream)

The live timeline places another process's rows against the present. The frame contract's `Frame.presentNanos` was
the tree's clock, which in a framework application is krono's logical time: it counts from its own zero and falls
behind after a stall, so it cannot be set beside anything stamped elsewhere. Fixed in vexelray-gui (`07dc481`, ruled
2026-10-30): `Frame.monoNanos` carries the same moment on `System.nanoTime()`'s clock. Due times stay on the tree clock.

## FN-2 · A run's rows counted from a zero the link did not say 🔬 (fixed upstream)

A probe row's `t_mono_ns` is `System.nanoTime()` less the probe's own start, and that start was not on the link, so
the Inspector could not put a row on any clock it shares. Fixed upstream (ruled 2026-10-30): atchung's
`Probe.originNanos` (`bb36290`), and the link's `StreamOpened.originNanos` since minor 1 (vexelray-gui `efa63e2`).
`LinkRows` adds it as a row crosses, and refuses a run too old to say it, rather than guess.

## FN-3 · `settle` never succeeds while a part is following the present 🔬

`ottermate settle` waits until no frame is owed. A live timeline owes every frame by design, so `settle` times out
("frame still owed") for as long as a run is attached, though nothing is wrong. The check script waits on a landmark
instead (`await status.run Inspecting`); since R1 slice 2, a script can also press Space to pause, after which
`settle` succeeds. Every application with a part that follows the present (a video, a live
chart) will hit this: `settle` could treat an asked half that is due every frame as continuous motion, as it already
treats a widget's, and say so in its reply rather than time out.

## FN-5 · A view's told half cannot read the present 🔬

The view decides, when the bench's `Timeline` arrives or a key is pressed, where its lane will come to rest and when a
handover starts (design.md 9.8): that needs the present, on the same clock the asked half reads as `Frame.monoNanos`.
`Gui.monoNanos()` is package-private, so the view reads `System.nanoTime()`, which is what the default clock returns.
It costs the stepped clocks a test would hand the `Gui`: they reach the asked half and not the told half. A public
`Gui.monoNanos()` (or the moment a message was taken, handed to a `@Subscribe`) would close it; any part that starts a
motion from a message will want it.

## FN-7 · A view cannot hear where the pointer is over a node 🔬 (fixed upstream)

Fixed in vexelray-gui (2026-10-30): `NodeEvent.POINTER` hears a `PointerEvent` (the pointer in client space, the
node's box, `localX`/`localY`, and `over`) on every move over the node or a descendant, folded to the newest per
frame, and once with `over` false when it leaves. Widget libraries have the same as `Seams.onPointer`.

Asked for by the author: a hover effect on each pass in the lane. A view hears a node's `CLICK` (with where it
landed), its `STATE` (normal, hover, pressed) and `DRAG`, but not where the pointer is while it moves over the node:
only the input dispatcher reads `PointerMoved`. A pass is a mark in a picture, not a node, so `STATE` cannot say which
one; and a node per pass (thousands) is not the answer. Not worked around: subscribing a view to the raw input topic
would bypass the dispatcher's hit-testing. Clicking works, since a click carries its position. A `NodeEvent.POINTER`
(the pointer's position while it is over the node, folded to the newest each frame, and leaving) would let any
picture-drawn chart, plot or timeline highlight what is under the pointer. Hover stays a colour change only, per the
stack's rule that nothing appears, moves or grows on hover.

## FN-6 · A node slid by `Drawn.offset` shows nothing beyond its own box 🔬

The passes lane slides one strip node by `Drawn.offset` for a glide. A node's picture is clipped to the node's own box
where it is drawn (`TreeRenderer.emitPicture`), so a strip as wide as the lane left the edge it slid away from empty
for the length of the glide, and the marks there appeared at once when it landed: seen by the author as marks
blinking at the left edge on a step forward. Worked around by making the strip fifteen lanes wide
(`View.SLIDE_LANES` each side) and shifting it back at rest, with the lane `clip(true).scroll(false, false)`: clipped
only, or the overflow gets a scrollbar (the framework's own diag said so, usefully). `Drawn.offset`'s javadoc says
nothing of this. Every part that slides a picture through a view (a scrolling chart, a ticker) will hit it: the
javadoc could say it, or a picture could be drawn unclipped inside a clipping parent, its marks culled by the
parent's clip rather than the node's box.

## FN-8 · Under `--logic=main`, a logic tick cannot be told from the widgets' 🔬 (fixed upstream)

The timeline's Logic lane is atchung's `tick` zone (`Tick.java`, `Lane.BUS`), and the GUI's widget tick writes the same
zone on `main`. On a logic lane the thread tells them apart (`vexel-logic` against `main`), so `Model` takes every
`tick` row not on `main`. Under `--logic=main` both are on `main`, with nothing else in the row to separate them (the
link's `Row` has no cause, and the zone's detail is only its length), so the Logic lane and the readouts' ticks are
empty there rather than wrong. Seen in a traced run (2026-10-30): `vexel-logic` and `main` each write about 100 `tick`
rows a second. A tick's own row, numbered and named for its `Tick` (design.md 7½, the row per tick), would close it; so
would the zone naming its tick (`tick logic`, `tick widgets`). The mode itself is also not said (design.md section 7).
Fixed upstream 2026-11-02 (R7), by FN-16's fix: the logic's `tick.ran` row names its tick, and `Model` holds a tick
zone on `main` until that row says whose it is, so the Logic lane is the logic's in both modes.

## FN-9 · Automation alone records no ticks and no GPU, and the template's pom dropped `-Dprobe` 🔬 (fixed upstream)

An application started with `--automation=0` and no `-Dprobe` records the `input`, `frame`, `layout` and `app` lanes
only (its startup line says so), so attached to one, the Logic, Drawing and GPU lanes stay empty with no word of why.
Worse, found 2026-10-31: the template's pom passes `-Dautomation` to the forked JVM by name and nothing else, so
`mvn exec:exec -Dautomation=0 -Dprobe=all` ran the app with automation's lanes only, and every "traced" run checked
in this file and in design.md before then (the author's too) had no bus, state, draw or GPU rows. Fixed, ruled by the
author: the template's pom (vexelray-framework) and this one pass `-Dprobe` and `-Dprobe.format` by name, blank
meaning unset; the link's `StreamOpened` says which lanes the run records (`recorded`, minor 3), and a lane the run
does not record has its name dimmed and the status line names it with how to start one that does (`status.lanes`).
Still a trap for any other pom that forks the JVM: a `-D` the forked command line does not name is silently dropped.

**Replaced by one setting 2026-10-31**, ruled by the author: four more traps were found under this one. The plug's
*Restart in debug mode* took the pom's blank `-Dprobe=` for a chosen probe and armed nothing, so Rasterware restarted with
automation's four lanes. Its own lanes left out `gpu` and `state` anyway. `-Dprobe=all` without `-Dprobe.format=csv`
traced nothing, and only traced rows reach the link. And `VEXELRAY_AUTOMATION` opened the sockets in a run whose probe
was off. Now the diagnostics socket asked for at launch is the whole setting: atchung's `LogConfig.inspected` makes
such a run record every lane, traced, and no probe setting narrows it (the restart passes nothing about the probe, and
the shell reads the environment as the Driver does). The link says its `InspectorLink.VERSION` in `StreamOpened`
(minor 4), and a run of another version is shown under a caution banner rather than trusted.

## FN-10 · A message's row names no sender, no receiver and no transport 🔬

A message published on the bus writes one row on the `bus` lane whose kind is its type and whose thread is the one
that published it. That is all the details panel can say of it: not which component sent it (the cause would link it,
and the recorder drops the cause, design.md section 7), not who received it (bus graph version 1 lists `@Subscribe`
mailboxes only, and most 0.2 receivers are `Inbox`es), and not how it travelled (state or edge topic, which mailbox,
its lane and capacity), which version 1 does not say either. Worked around by saying so in the panel: From is the
thread, and To and Transport say "not recorded yet". Bus graph version 2 (design.md 7½) and the kept cause would fill
all three; the row naming its topic would let the Inspector match it to the graph.

**Sender and receiver fixed upstream 2026-10-31**, ruled by the author: the cause is kept (FN-12), and atchung's
`Inbox` writes a `send` row (`<topic> from <inbox> <hops>`) when a component's step sends and a `receive` row
(`<topic> to <inbox> <hops>`) when a tick delivers, each in the message's own cause, so every hop between a source and
the GUI is a row. **Receiving method fixed upstream the same day**: atchung's `Inbox.subscribe` takes a mailbox name
and its `receive` row says it after the inbox's (`<topic> to widgets dev.sibarum.inspector.View#timeline <hops>`);
`Gui.mailbox`, the framework's `Views.mailbox` and `Inboxes.mailbox` pass it, and the processor names every
`@Subscribe` mailbox by its bus-graph name, `class#method`. A ledger's steps (`Ledger.on`) are still unnamed, so a
delivery to a component that hears through its ledger says the component only. Still not recorded: how a message
travelled (bus graph 2).

## FN-4 · No verb closes an application 🔬

A run started outside `--launch` is closed by clicking where the title bar draws its close button
(`click 1017,16`): the caption buttons are not nodes, so `find close` finds nothing and a script has to know pixel
positions. A `close` verb, or landmarks on the caption buttons, would make it a name.


## FN-11 · A disabled button keeps the focus, and with it Space 🔬

An `IconButton` (and `Button`) claims Enter and Space while it is focused, and a click focuses it. Disabling it takes
it out of the focus order but leaves the focus where it is, so a button disabled by its own press (the Inspector's
follow button, which is pressable only while the cursor is stopped) goes on swallowing Space, which the Inspector
binds to pause. Seen with `ottermate`: after a click on the button, Space did nothing and the tree showed the
disabled button `focused ring`. Worked around by never letting the button take the focus (`Ui.canFollow`); End is its
key. The widget could hand the focus on when it is disabled while focused, and a disabled button should not claim
keys at all.
Met again in R4: a click on the rows panel's table focused its body (`rowgroup ... focused ring`), so it is worked
around the same way (`gui.focusable(rows.rows().node(), false)`, in `Ui`). Whether a focused list takes Space and the
arrows ahead of a declared shortcut was not tested: Down still stepped by rows with the list focused. A control an
application means for the pointer alone could say so once, rather than each application unfocusing every one.

## FN-12 · The link dropped every row's cause, and a late reader could not name a cause's source 🔬 (fixed upstream)

The probe's CSV has a `cause` column: what set a row's work off, a source (`t03`) and its firing. The details panel
wanted it, to say an event was set off by an automation command, an input device, a timer or I/O. The live sink was
given it (atchung's `LiveSink.row(…, cause)`), but the recorder took only the form without it, so its ring, its
`Rows` and the link's `Row` never had one. And the run names its sources once, in `cause.source` rows written at
start-up, which an Inspector that attaches later, or a ring that has moved on, never sees. Fixed upstream 2026-10-31,
ruled by the author ("populated with as much helpful information as possible from within the framework"):
atchung-probe's `Cause.sources()` lists every source registered; vexelray-gui-recorder keeps each row's cause
(`Rows.cause`); the link's `Row` carries it as the CSV writes it (`cause`, minor 1) and `StreamOpened` hands over the
source table (`sources`, minor 2), both readable from an older writer as null. Still not recorded, and the next
things a troubleshooter asks: a message's receivers (FN-10), and which keys a pass's input edges were.

## FN-13 · No option takes the rest of the command line 🔬

The Inspector's `--launch <command>` was to take everything after it as the command to start, as `ottermate --launch`
does, so `inspector --launch mvn.cmd -o exec:exec -Dautomation=0` would work as typed. The framework's `Launch.parse`
has no such option: every `-x` or `--x` after it is parsed as the Inspector's own and refused as unknown, and the
words left over go to `rest` with no say in where they came from. Worked around with one setting holding the whole
command, `--launch="<command>"`, which `Child.words` splits on spaces outside double quotes. It costs the quoting: from
`mvn exec:exec` the value has to survive `${app.args}` inside the pom's `commandlineArgs` as well, so it was only tried
by starting the Inspector with `java` directly. The framework could let an application declare one key whose value is
the rest of the line (`@Setting(value = "launch", rest = true)`), parsed before the refusal of unknown options, and
`ottermate` could use the same rule.

## FN-14 · A write from outside a tick names no sender, only its thread 🔬

The topics panel counts what each part wrote on each topic. A component's write inside a tick is a `send` row that
names it (`<topic> from <inbox> <hops>`, FN-10), but a write from outside one, a source's `Sender.outside`, a job's
reply, a timer's beat, a widget's message, is only the publish row, whose kind is the topic and whose thread is the
one that published it. So a topic two sources declare (the Inspector's own `Rows`: `LinkRows` and `RecordingRows`)
could not say which wrote it. Worked around in `Model.writesOn`, by the framework's own thread names: a source's is
`vexel-source-<its name in kebab case>`, a destination's `vexel-destination-...`, the job lane's `vexel-job-<n>`, the
timer's `vexel-timer`, a view's the main thread. It holds while those names do, and says nothing when two parts share
a thread kind (two components that take the timer). The publish row could say who published it, as `send` does, when
the sender knows (`Sender.outside` is built for one part, `Sources.sender(shell, "<part>", topic)`).

## FN-15 · What reaches a job, a source or a destination writes no row 🔬 (fixed upstream for jobs)

A tick's delivery to a mailbox or an inbox is a `receive` row, so the topics panel can say how many of a topic's
messages each receiver was handed. A job's request, a source's start and stop, and a destination's open and write are
handed over by the framework (`Jobs`, `Sources`, `Destinations`), which writes no row, so those ends have no count.
Worked around by saying none (`End.UNCOUNTED`, shown as the part's name alone, and no delivered count for a topic
heard only that way) rather than 0, which would claim nothing arrived. The framework could write a `receive` row
there too, naming the part as bus graph 2 does (`<topic> to <part> <hops>`), which would also put those hops on a
cause's path. Fixed upstream for jobs 2026-11-02 (R7, vexelray-framework `0cbb1f4`): `Jobs` writes that `receive` row
as a request reaches a job (its hops 0, since an async subscriber is handed none) and a `job <name>` zone around its
run, so a job's deliveries are counted and its runs are the Jobs lane. A source's start and stop and a destination's
open and write still write none.

## FN-16 · A tick's row says its number but not whose tick it is 🔬 (fixed upstream)

atchung's `tick.ran` row (added for R3) numbers each `Tick`'s runs from one, and a `Tick` has no name. The framework
makes several: the logic lane's (`Logic`), the widgets' (`Gui`), and `Senders`'. Off the main thread that is no
trouble, since the logic's coordinator is the only tick on `vexel-logic`. Under `--logic=main` the logic's ticks and
the widgets' run on `main`, both write `tick #1`, `tick #2`, ... by their own counts, and a reader cannot tell which
tick a number is, the same fact as FN-8 from the other side. Worked around by reading tick numbers only off `main`
(`Model.setOnTick`, `Model.hopsOf`), so under `--logic=main` the Logic lane stays empty and a path's hops on `main`
name no tick. `Atchung.tick(name, arrival)` could take a name and write it in the row (`#12 logic 2 rounds ...`);
the framework would name its own (`logic`, `widgets`, `senders`), and FN-8 would go with it. Fixed upstream
2026-11-02 (R7): atchung's `Tick.named` (`480953a`) puts the name after the number, and the framework names the
logic's tick `logic` (`e4e4f55`). The widgets' stays unnamed, which is enough to tell the two apart.

## FN-17 · The logic lane's thread parks between ticks without a row 🔬 (fixed upstream)

The threads panel (R5) cuts each clock's turn into working, waiting, resting and unaccounted by its thread's rows.
The main loop's park is a row, `wait for events` (an idle zone), so the main thread's rest is measured. The logic
lane's coordinator parks in `Logic.runUntilStopped` (`LockSupport.parkNanos`, at most `PARK_NANOS` before it looks
again) and writes nothing, and the unpark that ends it (`Logic.arrived`) writes nothing either. From the rows, a tick's
turn is its `tick` zone and then a gap that could be rest, a stall or the scheduler, and the wakes and their latency
cannot be read. Worked around by calling that gap unaccounted, never resting, with the note "its park writes no row
(FN-17)", and by leaving the logic lane's wakes blank. The park could be `Probe.idleZone(Lane.BUS, "logic park")`
around the `parkNanos`, as the loop's is, and `arrived` a `wake` mark naming the thread it unparked; the ledger would
then read the logic lane's rest and wakes exactly as it reads the main thread's. Fixed upstream 2026-11-02 (R7,
vexelray-framework `e4e4f55`), as proposed: the park is that idle zone, and the arrival that ends one writes a single
`wake`, `message on logic`, on the thread that ended it.

## FN-18 · A satellite window's view has its `@Draw` asked by the main window's tree 🔬 (fixed upstream)

Fixed upstream 2026-11-10: `@View(window = "graph")` names the window a view's nodes are in, and the wiring has that
window's tree ask its `@Draw` (`Views.tree`); its `@Subscribe` methods stay on the main tree, which ticks while the
satellite is closed. `GraphView` has its dots again, seen moving with `ottermate --window graph shot`. What was found:

The graph panel's dots (moving along each busy arrow, as many a second as its sender writes) run from `View`'s
`@Draw`, offsetting and fading a floating node a dot. The graph window's `GraphView` is a `@View` of its own over the
satellite's tree, so it was given the same: a `Dots` state field and a `@Draw` placing nodes on its stage. The processor
accepted it, but the generated wiring registers it as `Views.draw(shell.gui(), ...)`, the main window's tree, whatever
window the view's nodes are in. Measured with `ottermate --window graph shot` (2026-11-10): every dot stood at the
stage's top left, where `floatAt(0, 0)` put it, in two shots a second apart; the main window's dots moved. The main
tree's `Drawn` ignores a node that is not in it, as its javadoc says, so nothing set them. Worked around by leaving the
graph window without dots: its arrows still say their rate and how long ago they were last written. The wiring could
register a view's `@Draw` with the tree of the window its constructor's window parameter is (the satellite's
`Window.gui()`), as it already knows which `GraphWindow` it builds the view from; or the processor could refuse a
`@Draw` on a view whose nodes it cannot place, rather than accept one that is never seen. This is also what TODO's
"easing the graph window's zoom needs a `@Draw` for a second window's view" will meet.

## FN-19 · A list's `Clicked` does not say whether Shift or Ctrl was held 🔬

The rows and replay panels move the cursor on a click (`ListView.Clicked`), and their rows can now be chosen with
Shift and Ctrl to copy, which must leave the cursor where it is. `Clicked` carries the list and the item only; the
modifiers that decided whether the click was a plain one, a range or a toggle are applied to the `SelectionModel`
inside `ListView.onRowClick` and then dropped. Worked around in `Ui.alone`: a click moves the cursor only when the
item it names is the selection's one member, which is what a plain click leaves and a Shift- or Ctrl-click (almost)
never does. It reads the model as it is when the view hears the message, a frame later, so a second click landing in
between would be judged by the later selection. `Clicked` could carry the click's modifiers, or which
`SelectionModel` operation it was (`at`, `toggle`, `extendTo`), so an application that acts on a plain click alone
asks the message, not the model.

## FN-20 · Automation cannot answer a file picker, so a save is never seen end to end 🔬

Export frame asks where to save with `PickFile` and writes on `Picked`. `ottermate` has no verb that answers a picker,
and the framework's `NativeDialogs` shows the OS's own over the window, which in a background run (`CLAUDECODE`) would
come up on the desktop of the person at it. So the export was seen in the window only as far as its button
(2026-11-10), and its path past the picker is held by `BenchTest` (a `Picked` told by hand) and `SaveExportTest`.
Under automation the framework could answer pickers itself: a verb (`pick <path>` or `pick cancel`) that answers the
oldest picker waiting, with `Picked`, and a picker held rather than shown while the socket is open and the run is in
the background, as the read-model already lists what is waiting.

## FN-21 · No letter-spacing, no glow, and an application's part of the title bar can take no slack 🔬

The redesign (2026-11-10) heads each card in wide-spaced capitals in a third face (Space Grotesk), glows the cursor,
the focused lane and the chosen controls in their own colour, and puts the run's picker, its warning and its buttons
in the title bar with the buttons at the right. Three things stood in the way, each approximated in `Ui`:

- **Letter-spacing.** A text node has a size, a weight and a face, and no tracking. The headings are capitals at
  `Type.SMALL` in the faint ink with no spacing. The face is not the gap: an application's build can name families of
  its own (`Node.font(String)`, `fonts.json`), and that was not tried here.
- **A coloured glow.** `Node.elevation` is a drop shadow in the palette's depth; there is no shadow in a colour of the
  node's own, so a glow on a node is not possible. The focused lane's glow is drawn by hand in the view's overlay
  (`View.focusGlow`, rings at falling alpha), which every application that wants one will write again.
- **The title bar's left.** `TitleBar.addLeading` takes nodes into a row that is as wide as its content and clips;
  the caption takes all the slack. So an application's controls there sit left after the lockup, and a long line
  among them cannot shrink to an ellipsis (no node has a maximum width): when the window is narrow the row is cut at
  its end. The run panel puts its words last so the buttons are never what is cut. `WindowInstrument`'s javadoc says
  why the bar's right is not the application's, so the fix is not there: a leading child that can take a share of
  the slack (a grow with a floor, ellipsizing its text) would do it.

## FN-22 · A list does not say when it is scrolled to an end, so it cannot load more there 🔬

The Events window was to page through the whole recording by scrolling: reaching the top or the bottom of its 200 rows
would load the stretch before or after. `ListView` says a click, a selection, an activation, a drop and a menu choice
as messages, and nothing about its scroll. The range exists (`ScrollAxes`, a `State<ScrollRange>` read off the
layout), but only as a state on the GUI thread to watch, not as a message a `@View` hears, and a view that watched it
would be code of its own running at a scroll. So the window pages with Earlier and Later buttons above the list
instead, each moving the stretch by half of it. Every application with a long log, a chat or a feed will want the
same: a list could publish an addressed `Reached(list, end)` edge message when its view first touches either end, as
it publishes `Clicked`.

Found beside it: `ottermate window <name>` right after the `click` that opens a satellite answers "no window" (the
window opens a moment later), and `await <window>/<landmark>` in a `--script` answers "this driver is window 'main'",
although the guide says a target may name its window. The check drove the window with one-off `--window events`
commands instead. An `await` that waits for the window to open, as the first window is waited for, would let one
script do it.

## FN-23 · A renamed install is removed only when the new name was not installed yet 🔬

0.1.x was installed under the id `inspector`; this one is `vexelray-inspector`, so the first Linux install of it went
beside the old one rather than over it. Both put `vexelray-inspector` on PATH and the new installer leaves a link it
did not make alone, so the old binary stayed what `~/.local/bin/vexelray-inspector` ran, and every application's
*Open the Inspector* (which runs that bare command) opened 0.1.x. `installer.json` now says `replaces: inspector`
(with `@VexelApp(formerNames = "inspector")` to match), which fixes an upgrade from 0.1.x. But vexelray-installer's
`install.sh` only looks at `replaces` when nothing is installed under its own id (`if [ "$old" = /dev/null ]`), so a
machine that already has both keeps both: it needs `sh ~/.local/opt/inspector/uninstall.sh --id inspector --yes` and
then the new installer run again, to put back the PATH link and desktop entry the two shared.

What the installer could do: check `replaces` on every run, and remove a replaced install still recorded beside its
own, as step 9 already does after a first install. The Windows `install.ps1` has the same condition (`if (-not $old)`).

## FN-24 · Reading a compiled drawing compiles in an XML parser 🔬

The title bar's wordmark is a compiled drawing, `/wordmark.sdgb`, and `Wordmark.face` reads it the one public way
there is: `SdgFile.read(byte[])` (vexelray-fields-sdg-format, at `ec9ea15`). That method takes either format. It
decodes the bytes as a compiled drawing when they start with `SdgFile.SIGNATURE`, and otherwise passes them to
`SdgXml.read` when they start with `<`, which calls `DocumentBuilderFactory.newInstance`. Native image cannot tell
which branch a call will take, so the XML branch is compiled in. Measured 2026-11-17, with
`-H:AbortOnTypeReachable=javax.xml.parsers.DocumentBuilderFactory` (the trace runs `Ui.<init>` → `Wordmark.bar` →
`Wordmark.face` → `SdgFile.read` → `SdgXml.read` → `SdgXml.parse`) and `--emit build-report`. The image carries the
JDK's whole Xerces: the DOM parser, schema validation, DTDs, XInclude and XPointer. That is 3.05 MB of
`com.sun.org.apache.xerces` code, plus `javax.xml` and `jdk.xml` and their share of the metadata, about 5 % of a
58 MB executable. Nothing on the class path refers to an XML API directly, so `SdgFile.read` is the whole cost.

Nothing is done about it here, and the application cannot get around it. The binary decoder (`DrawingIntrabuf.CODEC`,
then `SdgFile.SchemaMapping.fromSchema`) is package-private. And the wordmark is only the first path the trace found:
vexelray-framework-shell's own `Mark` and `AboutIntro` call `SdgFile.read` too, so dropping the wordmark would keep
the parser.

What the framework could do: a public reader that only takes the compiled format, such as
`SdgFile.readCompiled(byte[])`, which throws on anything without the signature. The shell's `Mark` and `AboutIntro`,
and each application's wordmark, would then use it. XML would stay an authoring format, read by tools and at build
time. Since the shell itself takes the XML path, every framework application's native image pays about 3 MB for it
today, whatever it draws.

## FN-25 · Nothing in the stack reads another process's CPU and memory, so the Inspector reads it itself 🔬

The strip of stats wanted the inspected run's CPU and memory beside its FPS. The stack has no such reading: meter.md
section 4's `ProcessCpu` (cycle counters per thread, in `vexelray-os-windows` behind `vexelray-os-api`) has not
landed, `vexelray-os-windows`'s `Kernel32` binds none of the calls, and the JDK's `ProcessHandle.info()` gives
another process's CPU time but not its memory.

What was done: `ProcessMeters` in `-core`, answered by two OS modules of the Inspector's own,
`vexelray-inspector-windows` (`OpenProcess` with `PROCESS_QUERY_LIMITED_INFORMATION`, `GetProcessTimes`,
`K32GetProcessMemoryInfo`, `GlobalMemoryStatusEx`, through `Ffi`) and `vexelray-inspector-linux` (`/proc/<pid>/schedstat`,
`status`, `/proc/meminfo`), found through `ServiceLoader` as the stack's own platforms are, since `vexelray-build`'s
`isolate` refuses either in `-core`. The link reader reads the process every 250 ms and puts each reading on the tape
as a row (`process sample`). No application before this one had OS modules of its own: `vexplore-windows` and
`-linux` are empty folders.

What it costs: two modules and a services file each, and on Windows a CPU figure accounted in scheduler ticks
(15.6 ms), good to a few percent of one core over a second, which is exactly what meter.md says not to trust for idle
measurements. The readings are from outside the run, so they need its pid, and a recording has none.

What the framework could do: land `ProcessCpu`, with process memory beside it (working set, private bytes; RSS on
Linux) and the machine's, as a `vexelray-os-api` interface that takes a pid, not only the current process. The
Inspector's two modules would then go. Better still, the link's `Snap` could carry the run's own figures, read from
inside, with the heap and GPU memory that only the run itself can see (`Snap`'s javadoc already reserves heap).

## FN-26 · A `Select` does not clip a value wider than itself 🔬

The run picker in the title bar is a fixed 14 rem wide, as a `Select` reserves its width. Its closed strip's value
text is `Length.FILL` with `wordWrap(false)` in a row with `scroll(false, false)`, and a value longer than the strip
is drawn past its right edge: "VexelRay GUI Demo · pid 22780" ran into the Run again button beside it (seen in the
native build, 2026-11-19). The Inspector now gives the closed strip a shorter `summary` (the application's name, no
pid) and moved the run's note to the status line, so the title bar holds only controls. A title long enough still
overflows.

It costs every application that puts a select in a row of other controls a guess at how long its values can be.
Upstream, the strip could clip its value text to its box, with an ellipsis, as a text field clips what it holds.

## FN-27 · Rows name the kind of work, not what it was about 🔬

A reader of the rows panel wants each row to say what happened, to what, and why. Most rows say only the first. The
Inspector's [row audit](row-audit.md) (2026-11-21, 186,807 rows of its own run) found that about 105 of 130 kinds are
shown as written, and for most of them the detail is a duration or a count. The Inspector now folds or rewords what it
can from rows already recorded (`PassParts` for a pass's breakdown; `Listing` for drains, publishes, baton passes,
parks and wakes). These are the rows it cannot finish, because the name it needs was never written:

| row | written at | what is missing | what it could write |
| --- | --- | --- | --- |
| `pump drain`, `pump delivered` | atchung `Pump.java:194,203,298,300` | which pump. A `Pump` has no name, and the GUI's two pumps drain one after the other on main. The Inspector names a drain from the `<topic> batch` rows inside it, but a drain that emptied nothing has none | the pump's name in the detail, `main.input 46.2us`, as `Gui` names its trees |
| `deliver`, `enqueue`, `drop` | atchung `PumpedReg.java:216-290,492,709,729` | never written for the GUI's mailboxes: `PumpedReg` writes them only for a named mailbox (`rowName = mailbox`), and the GUI subscribes its own unnamed, so no `deliver` row is in the sample | the GUI naming its mailboxes by tree and topic (`main.mutations`), which would also make a full mailbox say whose it is |
| `mutation layout` / `draw` / `unchanged` / … | vexelray-gui `Reconciler.java:1399-1411` | which widget: the detail is `SetProp node=75 PADDING_X=null`, and nothing in the recording maps a node id to a widget, a landmark or an address (only the automation tree knows, and it is not recorded) | the node's landmark or `Gui.address` when it has one, or a row when a node is made (`node 75 = main/calc.display`) that a reader can join on |
| `<topic>` publish, `uncaused <thread>` | atchung `Atchung.java:99,118` | who published it and for what: 14,184 publishes on main in the sample had no cause, and the count names only the thread | the publishing component's name; and, for the GUI's own publishes, the cause of the frame they were made in |
| `state <committer>` (`state set`) | atchung `State.java:106` | which state: the zone is named by the committer (`set`, `replace`), and every state has those | the state's name before the committer's, `state Doc.set` |
| frame `wake`, `wake.wired` | vexelray-gui `Gui.java:1648,2554` | which window: `Gui@1aa7ecca` is an identity hash, though `Gui.name()` exists | `Gui.name()` in place of the hash, `mutation on main` |
| `gate.woke` | kronometer `Gate.java:59` | anything: its detail is empty. The Inspector pairs it with the `gate.open -> <thread>` before it, which works only while both are in the stretch read | who opened the gate, `<- kron-kernel` |
| `effect@<clock>` | kronometer `Kron.java:678` | whose effect: the span is named by the clock alone, so 565 effects in the sample on `shred-0` are indistinguishable | a name given at `Kron.effect(...)`, or the caller's class |

What it costs: each of these is a row the reader sees and cannot act on, and they are the bulk of the rows. The
Inspector's guesses (a drain named by its batch rows, a handoff by its gates) hold only while every row they lean on is
in the stretch read, and say nothing when it is not.

What the framework could do: one rule for every probe call, that a row names the thing it is about (the pump, mailbox,
node, state, window or effect), with the name chosen once, where the thing is made, and not composed on the hot path.
Most of the names already exist (`Gui.name()`, a mailbox's name, `Topic.name()`); the rows just do not use them.

## FN-28 · A closed window's tree takes every edit and applies none, and when its mailbox fills the main thread waits on itself 🔬

Two Inspectors inspecting each other (2026-11-23, about 89,000 rows a second between them) each hung: the main
thread made no progress for 10 s and the watchdog ended it. Its stack was `EventsView.slice` → `EventsWindow.show` →
`ListView.reveal` → `Table.buildRow` → `Trees.create` → `Atchung.publish` → `PumpedReg.doDeliver`, in
`Object.wait`. The events window was not open.

What the probe CSV shows (one Inspector inspecting the Scheduler, 2026-11-23, `vexelray-inspector-probe.csv`): every
tree whose window is not open has a `vexelray.gui.<tree>.mutations depth` that never once goes down: `topics` 1,177,
`keymap` 3,220, `replay` 1,154, `cursor` 726, and `events` climbing from startup to 24,515 in two minutes, about 550 a
step of the cursor; only `main`'s drains, to 10. The framework drains a tree's mutations only in that tree's frames,
and a closed window's tree has none (`WindowClosed`: "its tree is still there"). The mailbox folds by cell, so most
views' edits stay bounded by the size of their tree, but the events view revealed the cursor's row in a list that
builds a row's nodes again whenever the window jumps (`ListView.realize`), and every new node is a new cell. At
65,536 cells `Backpressure.BLOCK` parks the publisher until a drain makes room, and the publisher was the main thread,
the only thread that drains it. Navigation had the same shape and was fixed upstream by judging it where it is
published (`Gui`, `navSub`); the mutation channel still has it.

The Inspector now draws in the events window only while it is up: `EventsView` hears `WindowOpened`/`WindowClosed`
for its window, keeps the last stretch while closed and shows it on opening. With that, two Inspectors inspecting each
other at up to 125,000 rows a second for three minutes, 281 cursor steps each, kept `events` at 1,371 (the window's
own build). The other closed trees still hold their edits until opened; they are bounded, so they were left.

It costs every application with a satellite window the same hang, found the same way: a view of a closed window that
moves a list. Upstream, any of these would stop it:
- a `BLOCK` publisher that is the mailbox's own drain thread fails at once (`MailboxOverflow`, naming the tree), since
  it can never be woken; that turns a 10 s watchdog halt with a misleading stack into a named fault on the first
  publish past the bound, as the user's rule for mailboxes asks (bounded, and fail when full);
- a closed window's tree is drained, or reconciled without layout, each frame of the main window, so edits to it
  cost what edits to an open one do;
- a `@View(window = ...)` is not delivered to while its window is closed, and is told the latest of each topic it
  hears when the window opens (the topics are mostly `Topic.state`, so the latest is what it needs).

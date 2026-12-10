# Changelog

Every entry here is a fact about a released version. The record of *why* is `:knowledge`
metadata on the vars and namespaces themselves; see AGENTS.md for how to reach it.

## Unreleased — towards 0.1

The first version meant to be used from outside the repository it was built in.

- The graph algorithms come from `io.github.robertluo/digraph`, a library shared with
  clj-petri, and `graph` delegates to it with its signatures unchanged. `components` is
  Tarjan's algorithm, linear in the size of the graph where it was quadratic, and neither it
  nor `isomorphism` recurses, so neither can overflow the stack on a deep graph. The
  components found are the same.
- `drive` replays the run it is handed once and carries the state each turn lands in to the
  next, where it replayed the whole run every turn, and again for every event applied: a run of
  n events costs n applications and not the square of n. For a `:context` that is a function of
  the state and the event, what it answers is unchanged, and so is what `:on` is told; one that
  reads an atom or a clock, or counts its calls, is now asked once per event and not on every
  turn's replay. `step`, `advance` and `where` still answer a run from its events alone.
- On the JVM a fingerprint is digested with the host's own SHA-256, two orders of magnitude
  faster than the one written out, which ClojureScript still uses; a property test holds the two
  equal, and every fingerprint is unchanged. `canonical` prints each part once to sort it, where
  `sort-by pr-str` printed both sides of every comparison; the order, and so every fingerprint,
  is the same. Together a fingerprint costs a tenth to a twentieth of what it did.
- An edge whose event is a pure lift is checked with its guard: a key its `:when` requires is
  required in what the edge hands its target, and holds the guard's schema where that is
  narrower. One event may branch to targets that need different keys, each guard requiring its
  own case's. A handler that computes its answer is checked as before. An event built from its
  schema alone says so with `:lift true`.
- Each `check/Reason` says what both sides hold at its key, `:takes` and `:holds`, for every
  kind. A transition's reason says the crossing that refused, `:crossing` `:enter` or `:answer`,
  and where the produced key came from, `:source` `:state`, `:event`, `:yield` or `:machinery`.
  A `:target-refuses` problem carries its edge's `:when`. Two crossings that refuse at one key
  give a reason each.
- A `:malformed` problem carries `:why`, malli's explanation of the part as data: a vector of
  `shapes/Reason`, each place refused by its path into the part, with the schema it broke as a
  form (the key's own where it is missing), malli's kind of refusal and the value there. A
  function in either is the symbol `fn`. Never `humanize`'s words. Before, it named only the kind
  and the id.
- `check/judged` answers `admits`'s verdict with its reasons: each key path, and whether the key
  is `:absent`, `:maybe-absent`, `:undeclared` or a `:mismatch`, with an enum's `:values` the
  target does not take. Every check row that is `:no` carries them under `:reasons`, and so do
  `:target-refuses`, `:view-unavailable`, `:reads-unavailable`, `:yield-unavailable`,
  `:seed-unavailable` and `:seed-refused`. `:machine-cannot-start` carries `:why`, the same
  vector of `Reason`.
- `shapes/Referential` and `check/Structural` type every fault `problems` answers, each kind a
  closed map of the evidence it carries, and `problems` declares them.

- `fingerprint` on the facade: a stable SHA-256 identity for a shape.
- `dot` answers the drawing as graphviz source built from plain data; `draw!` renders it,
  writes a file with `:save`, opens a PNG without one, and swallows nothing — where graphviz
  leaves no usable file or nothing can open one, it throws.
- `drive/reorder-agrees`, a witness that applies a licensed pair of events both ways, and
  `drive/licence-agrees`, the soundness property over generated shapes that the concurrency
  licence had never had.
- Every function written by the machine carries the library's own `shape/Shape` in its
  signature.
- core.async 1.9.865, test.check 1.1.3. test.check is a runtime dependency on purpose:
  `check/laws` generates through malli.generator.
- ClojureScript: every namespace is `.cljc`, and the suites that do not block run on node as
  well as on the JVM (`clojure -M:cljs-test`, and in `clojure -T:build ci`). `draw!` and
  `async/blocking` are the JVM's alone. `fingerprint` computes SHA-256 itself and is the
  same on both hosts; every fingerprint is unchanged. `compile`'s missed-event sentinel is
  compared with `=`, which ClojureScript needed.
- A drawing (`labelled`, and so `dot` and `draw!`) orders its nodes by id and its edges by
  printed form, so one shape is one drawing on both hosts. Nodes followed declaration order
  before, and only for shapes of eight states or fewer.
- The implementation namespaces are renamed, since in ClojureScript a namespace `a.b.c` and
  the facade's var `a.b/c` are one JavaScript path: `robertluo.state-graph.shape` is
  `.shapes`, `.compile` is `.compiler`, `.drive` is `.crank`. The facade is unchanged, and
  the implementation namespaces are no longer API.
- core.async replaces manifold, towards ClojureScript: `.async` is `.cljc`. `run`, `async/drive`
  and `async/fan` answer a channel of results and a promise-chan for `:done`, and take a
  channel of events. A step that throws delivers the exception itself on `:done`, unwrapped.
  A handler may answer a channel, delivering its map or an exception; `async/blocking` runs
  such a shape synchronously on the JVM, where `compile`'s default still derefs a delay, a
  promise or a future. `fan` delivers the defect that stopped any one machine rather than
  waiting on it for ever.
- No graph library: ubergraph is gone, and with it loom, potemkin's graph type, specter,
  dorothy, two priority maps and a ClojureScript 1.7.170 that had ridden onto every JVM
  classpath. A shape is a plain map, `{::nodes {id attrs} ::edges #{edge}}`, and `shape/Shape`
  is a closed malli schema over it. `shape/state-schema`, `shape/successors` and
  `shape/predecessors` are new, and are how `check` reads a shape. Fingerprints are unchanged.
  `check/labelled`, and so `dot` and `draw!`, now refuse a value that is not a shape;
  ubergraph used to throw on one by accident.
- Walking a shape as a graph, on the facade: `path` and `paths` (shortest, as edges),
  `components` (strongly connected), `topsort` and `dag?`, `isomorphism` (the same machine
  with its states renamed) and `subgraph?`, and `out-degree` and `in-degree` (counting edges).
  They are built on `robertluo.state-graph.graph`, a new `.cljc` namespace below `shape` that
  holds the same algorithms over plain labelled multigraphs.
- `labelled` and `machines` on the facade: the drawing as data, and the machine nested in each
  node. A caller that draws every level itself needs no implementation namespace.
- `drive`, `step`, `advance`, `where` and `awaiting` keep nothing between calls. They had
  memoized the compiled shape and its confluence lookup on the shape itself, so a process that
  built a shape per run kept every one until it exited, about 1 MB a run. `drive` compiles once
  for the whole run; each of the others compiles once per call. The API is unchanged (#10).
- A smaller public surface: `compile/Patch` and `drive/Applied` are gone, being schemas nothing
  validated with, and `check/produced`, `check/continued`, `shape/combines-of` and
  `shape/completions` are private. What a user is promised is the facade and what the README names.
- Running the suites needs graphviz on the `PATH`: the drawing tests render for real.
- The README's limit on a handler raising events is rewritten. The machine has found its own
  events through `:report` and `drive` since the crank landed; the old paragraph predated it and
  said there was no run-to-completion. What stays refused is only the handler doing it.
- No question about the library is left open. Ten `:open` knowledge nodes are superseded by
  decisions; seven of them were a consumer's wants, and the library decides nothing about what a
  consumer models with it — what v1 does not do is a specification, not a backlog.
- Its own repository, `github.com/robertluo/state-graph`, split out of `smart-boundary` on
  2026-09-16 with its history. Until it is on Clojars the coordinate is
  `io.github.robertluo/state-graph {:git/url "https://github.com/robertluo/state-graph" :git/sha "<a commit>"}`.
- Licence: MIT. Coordinates: `io.github.robertluo/state-graph`; `clojure -T:build ci`
  builds the jar and `clojure -T:build deploy` publishes it.

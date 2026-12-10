(ns robertluo.state-graph.graph
  "THE BOTTOM: a labelled multi-digraph as plain data, and the algorithms over it.

   A GRAPH IS {:nodes {id label} :edges [edge ...]}, an edge being a map carrying :from and
   :to and, beside them, whatever else it carries — which is its LABEL. The edges may be a
   set or a sequence, and a sequence may hold one edge twice: a multigraph counts it twice.

   IT KNOWS NOTHING OF STATES, EVENTS OR SCHEMAS. `shape` stores a machine in this form and
   puts these to a machine's use; nothing here asks what a node or an edge means. That is
   what lets it be written once, for both hosts, and tested against a reference model rather
   than against a machine.

   THE ALGORITHMS ARE robertluo.digraph's, a library shared with clj-petri: this namespace
   keeps the vocabulary and the signatures, and delegates.

   Requires malli, for its signatures, and robertluo.digraph."
  {:knowledge
   [{:id :the-graph-algorithms-are-generic-and-below-the-shape
     :kind :decision
     :says "Graph algorithms live in their own namespace BELOW `shape`, over plain {:nodes {id label} :edges [edge]} data, and know nothing of states, events or schemas. `shape` converts a machine into that form and answers in its own vocabulary — a path of events, an isomorphism of state ids."
     :why "Chosen over putting them in `shape`, which would have grown generic code unrelated to states and events, and over `check`, which sits above `shape` and `compile` so that nothing below could ever have asked for a path. Generic code tests against a reference model with no machine around it, and is .cljc from its first line, which is the portability the graph was taken in-house for."
     :from "the author, 2026-09-25, choosing the new namespace for shortest paths, strongly connected components, topological order, isomorphism, containment and degree"
     :when "2026-09-25"}
    {:id :a-graph-algorithm-is-written-rather-than-borrowed
     :kind :decision
     :says "Each algorithm here is the plainest one that is correct at the size of a state machine — a component is the meet of a forward and a backward closure, a topological order is Kahn's, an isomorphism is a backtracking search pruned by label signatures — rather than the fastest one known."
     :why "A state machine has tens of states and not millions, and the whole reason the graph library went was that borrowing one cost more than writing what was used. Where the size assumption breaks, the component and the isomorphism search are what to replace first."
     :cites [:the-graph-algorithms-are-generic-and-below-the-shape]}
    {:id :the-graph-algorithms-are-shared-with-clj-petri
     :kind :decision
     :says "The algorithms here moved to robertluo.digraph, a library of their own that clj-petri uses too; this namespace keeps its vocabulary and signatures and delegates. A component is now found by Tarjan's algorithm, linear and on an explicit stack, and the isomorphism search backtracks on an explicit stack."
     :why "clj-petri explores Petri net state spaces of a hundred thousand markings, where the meet of a forward and a backward closure per component is quadratic and a recursive search overflows the stack. Writing the faster algorithm once, for both, was chosen over clj-petri depending on state-graph for its graph code."
     :from "the author, 2026-12-10, asked whether clj-petri should depend on state-graph for graph code or the algorithms move to a small library both use: \"shared it\""
     :when "2026-12-10"
     :see [:robertluo.digraph]
     :cites [:the-graph-algorithms-are-generic-and-below-the-shape]
     :supersedes [:a-graph-algorithm-is-written-rather-than-borrowed]}]}
  (:require [robertluo.digraph :as digraph]))

;;; ---------------------------------------------------------------- vocabulary

(def Edge
  "An arrow: where it leaves, where it lands, and whatever else it carries, which is its
   label."
  [:map [:from :any] [:to :any]])

(def Graph
  "{:nodes {id label} :edges [edge ...]} — a labelled multi-digraph. The edges may be a set
   or a sequence."
  [:map
   [:nodes [:map-of :any :any]]
   [:edges [:or [:set Edge] [:sequential Edge]]]])

(def Adjacency
  "{node -> the nodes one edge away}, an entry for every node whether or not an edge
   touches it."
  [:map-of :any [:set :any]])

;;; ---------------------------------------------------------------- adjacency

(defn successors
  "{node -> the nodes ONE EDGE AWAY}, for every node; empty where a node has nowhere to go."
  {:malli/schema [:=> [:cat Graph] Adjacency]}
  [g]
  (digraph/successors g))

(defn predecessors
  "{node -> the nodes ONE EDGE BEFORE it}, for every node — `successors` with every edge
   reversed."
  {:malli/schema [:=> [:cat Graph] Adjacency]}
  [g]
  (digraph/predecessors g))

(defn reachable
  "Every node reachable from `roots` along `next-of` — an Adjacency, forwards or backwards —
   the roots included."
  {:malli/schema [:=> [:cat Adjacency [:sequential :any]] [:set :any]]}
  [next-of roots]
  (digraph/reachable next-of roots))

;;; -------------------------------------------------------------------- paths

(defn paths
  "{node -> the SHORTEST PATH to it from `from`}, a path being a vector of EDGES, for every
   node reachable from `from` — [] for `from` itself, and no entry for a node nothing
   reaches.

   Shortest in EDGES, found breadth first. Where two paths tie, the one found first wins, and
   out-edges are tried in printed order so that it is the same one every time — which holds
   where the edges are plain data."
  {:malli/schema [:=> [:cat Graph :any] [:map-of :any [:vector Edge]]]}
  [g from]
  (digraph/paths g from))

;;; ------------------------------------------------------------------ structure

(defn components
  "The STRONGLY CONNECTED COMPONENTS: every node in exactly one set, and two nodes in the
   same set exactly when each reaches the other. A node on no cycle is a component of one."
  {:malli/schema [:=> [:cat Graph] [:set [:set :any]]]}
  [g]
  (set (digraph/components (successors g))))

(defn topsort
  "The nodes in an order every edge goes FORWARD in, or nil where there is a cycle — a
   self-loop included. Kahn's: a node is placed once nothing is left that leads to it, and
   of the nodes ready together the first in printed order goes first."
  {:malli/schema [:=> [:cat Graph] [:maybe [:vector :any]]]}
  [g]
  (digraph/topsort g))

;;; --------------------------------------------------------------- comparison

(defn isomorphism
  "A one-to-one renaming of `a`'s nodes onto `b`'s under which every node keeps its label and
   the edges, labels and all, are exactly `b`'s — as {node-of-a node-of-b} — or nil where
   there is none.

   A backtracking search. Each node of `a` may only go to a node of `b` with the same
   signature — its own label and the labels of the edges in and out of it — and each choice
   is checked against the pairs already made, so a wrong one is abandoned at once. Where
   several renamings exist, the one found first is answered, the candidates being tried in
   printed order."
  {:malli/schema [:=> [:cat Graph Graph] [:maybe [:map-of :any :any]]]}
  [a b]
  (digraph/isomorphism a b))

(defn subgraph?
  "Is `a` contained in `b` as it stands — every node of `a` in `b` with the same label, and
   every edge of `a` in `b` as many times as `a` has it? No renaming: containment under the
   identity."
  {:malli/schema [:=> [:cat Graph Graph] :boolean]}
  [a b]
  (digraph/subgraph? a b))

# Greedy and Heap / Priority Queue

## Greedy Algorithms
Greedy algorithms make a locally optimal choice at each step with the goal of reaching a global optimum. Always verify whether greedy is valid (or whether DP is needed because local choices block better global states).

- **Interval Problems:** Sort by end time (`Non-overlapping Intervals`, `Minimum Arrows`) or start time (`Merge Intervals`).
- **Jump & Reachability:** Track `farthestReach` greedily (`Jump Game I & II`).
- **Gas Station / Scheduling:** Validate exchange property on small counterexamples before coding.

## Heap / Priority Queue
- **Top-K Elements:** Use a min-heap of size `k` for K largest elements (`O(n log k)`), or a max-heap of size `k` for K smallest elements.
- **K-Way Merge & Scheduling:** Merge K sorted lists, Task Scheduler, Meeting Rooms II (min-heap tracking earliest ending meeting).
- **Two Heaps:** Max-heap for lower half + min-heap for upper half to maintain streaming median in `O(log n)` per insert.

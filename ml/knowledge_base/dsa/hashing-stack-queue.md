# Hashing, Stack, and Queue

## Hashing
- **Use Cases:** O(1) average lookup for complements (`Two Sum`), deduplication, grouping (`Group Anagrams`), and tracking longest consecutive sequences.
- **Prefix + Map:** Store earliest index of a prefix sum/state to find longest subarray matching a target condition.

## Stack & Monotonic Stack
- **Standard Stack:** Balanced parentheses, expression evaluation, undo history, and iterative DFS.
- **Monotonic Stack:** Maintains strictly increasing or decreasing values (`Next Greater Element`, `Daily Temperatures`, `Largest Rectangle in Histogram`). Each element is pushed and popped at most once -> O(n).

## Queue & Monotonic Deque
- **Queue (FIFO):** Breadth-First Search (BFS) level traversal in trees/graphs and multi-source shortest steps on unweighted grids.
- **Monotonic Deque:** Tracks sliding-window maximum or minimum in O(n) amortized time.

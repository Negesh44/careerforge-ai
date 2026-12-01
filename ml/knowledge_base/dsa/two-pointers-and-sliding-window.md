# Two Pointers and Sliding Window

## Pattern Recognition

Both patterns shrink nested loops over linear sequences down to O(n) linear scans.

### Two Pointers
- **Opposite Ends (`left`, `right`):** Best on sorted arrays (`Two Sum II`, `3Sum`, `Container With Most Water`, `Trapping Rain Water`). Move whichever pointer improves or preserves the invariant.
- **Fast & Slow Pointers:** In-place deduplication, moving zeroes, partitioning elements, and cycle detection.

### Sliding Window
- **Fixed-Size Window:** Maintain window state as `right` expands and `right - k` leaves (e.g., max sum subarray of size `k`).
- **Variable-Size Window:** Expand `right` to include elements; shrink `left` in a `while` loop whenever the window constraint is violated (longest substring without repeating characters) or satisfied (minimum window substring).

## Common Pitfalls

- Updating answer before shrinking vs after shrinking the window invariant.
- Forgetting to decrement frequency counts cleanly when `left` advances.

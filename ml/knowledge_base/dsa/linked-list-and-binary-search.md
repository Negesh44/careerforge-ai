# Linked List and Binary Search

## Linked List Patterns
- **Dummy Head Node:** Simplifies edge cases when inserting or deleting at the head (`Merge Two Sorted Lists`, `Remove Nth Node From End`).
- **In-Place Reversal:** Track `prev`, `curr`, and `next` pointers carefully; practice reversing full lists and k-groups.
- **Floyd's Cycle Detection:** Fast pointer moves 2 steps, slow moves 1 step; detects cycles in O(1) space and locates cycle entry.

## Binary Search Patterns
- **Standard & Bound Search:** Classic `left <= right` vs boundary search (`lower_bound` / first true predicate).
- **Rotated Sorted Arrays:** Determine which half `[left..mid]` or `[mid..right]` is sorted before discarding half the search space.
- **Binary Search on Answer Space:** When feasibility `canAchieve(x)` is monotonic over an answer range (`Koko Eating Bananas`, `Capacity To Ship Packages`, `Split Array Largest Sum`), binary search the answer in O(log(range) * check).

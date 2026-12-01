# Arrays and Strings

## Why Arrays & Strings Appear in Almost Every Interview

Arrays and Strings test indexing accuracy, boundary handling, time/space trade-offs, and your ability to reduce O(n^2) brute force into O(n) or O(n log n) passes.

## High-Frequency Patterns

- **Prefix Sums & Difference Arrays:** Precompute running sums (`prefix[i]`) to answer subarray-sum queries in O(1), or combine with a hash map to count subarrays matching a target sum `k`.
- **Kadane's Algorithm:** Maintain local best vs global best when solving maximum subarray sum problems in O(n) time and O(1) space.
- **In-Place Array Manipulation:** Cyclic sort, Dutch National Flag partitioning, matrix traversal/rotation, and running suffix products.
- **String Frequency & Anagrams:** Use fixed-size 26-element arrays or hash maps for character counts, palindrome checks, and substring matching.

## Practice Guidance

Start by coding clean O(n^2) verification first, state its complexity aloud, then identify redundant recomputation (prefix sums, hash lookup, or sorting) to optimize. Always check empty inputs, single-element arrays, negative numbers, and integer overflow.

# Dynamic Programming (DP)

## Systematic Approach to Solving DP Problems

Dynamic Programming applies when a problem exhibits **overlapping subproblems** and **optimal substructure**. Break every DP problem into four explicit steps:

1. **Define State:** State clearly in words what `dp[i]` or `dp[i][j]` represents (e.g., "minimum cost to reach step `i`" or "LCS length of prefixes `s[0..i]` and `t[0..j]`").
2. **Identify Base Cases:** Empty prefix, single element, zero capacity, or out-of-bounds boundaries.
3. **Write State Transition (Recurrence):** Express `dp[state]` using smaller subproblems.
4. **Determine Computation Order & Space Optimization:** Convert top-down memoization into bottom-up tabulation, then compress 2D rows to 1D if each row only depends on the previous row.

## Core DP Categories to Practice
- **1D Linear DP:** Climbing Stairs, House Robber, Coin Change, Word Break, Longest Increasing Subsequence.
- **Grid DP:** Unique Paths, Minimum Path Sum, Maximal Square.
- **Knapsack / Subsequence DP:** Partition Equal Subset Sum (0/1 Knapsack), Unbounded Knapsack, Longest Common Subsequence, Edit Distance.
- **Stock / Interval DP:** Buy & Sell Stock with state machines, Burst Balloons.

If you struggle with DP, solve 5 Easy/Medium 1D problems with top-down recursion + memoization first before writing bottom-up loops.

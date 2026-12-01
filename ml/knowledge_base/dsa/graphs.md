# Graphs

## Representations & Traversals
- Use adjacency lists for sparse graphs (`O(V + E)` space) and maintain a `visited` set before enqueuing in BFS to prevent duplicate queue entries.
- **BFS:** Shortest path on unweighted graphs, grid distance (`Rotting Oranges`, `Word Ladder`), bipartite check.
- **DFS:** Connected components, flood fill (`Number of Islands`), cycle detection on directed graphs (3-color state: unvisited, visiting, visited).

## Core Graph Algorithms
- **Topological Sort (Kahn's BFS with In-Degree or Postorder DFS):** Dependency resolution and scheduling (`Course Schedule I & II`).
- **Union-Find (Disjoint Set Union):** Path compression + union by rank/size for dynamic connectivity, cycle detection in undirected graphs, and Kruskal's MST.
- **Shortest Path:** Dijkstra's algorithm with a min-heap for non-negative edge weights (`O((V + E) log V)`), Bellman-Ford when negative edges exist.

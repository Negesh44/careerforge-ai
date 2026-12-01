# Trees and Binary Search Trees (BST)

## Core Tree Traversals
- **DFS (Preorder, Inorder, Postorder):** Recursive or explicit stack traversal. Postorder is ideal for bottom-up aggregates such as tree height, subtree sums, balanced-tree checks, and tree diameter.
- **BFS (Level-Order Traversal):** Queue-based traversal processing `levelSize = queue.size()` nodes per depth (`Right Side View`, `Zigzag Level Order`).

## Essential Tree Problems
- Lowest Common Ancestor (LCA) in binary tree vs BST.
- Serialize / deserialize binary trees, construct tree from preorder + inorder traversals.
- Maximum path sum (tracking single-branch return vs global split path).

## Binary Search Tree (BST) Invariant
- Inorder traversal of a valid BST yields keys in strictly sorted order.
- Enforce `[minBound, maxBound]` intervals top-down when validating a BST rather than checking only immediate children.

# Compiler Project

## Optimizations Implemented

### 1. Constant Propagation

- The `visitAssignExpr` method identifies assignments where the right-hand side is a constant (e.g., an integer or boolean literal).
- These constants are stored in a `Map` (`constants`) that tracks the variable name and its constant value.
- The `visitVarRef` method replaces occurrences of variables with their constant values if they are found in the `constants` map.
- If a variable is reassigned or invalidated (e.g., inside a loop), it is removed from the `constants` map to ensure correctness.

---

### 2. Constant Folding

- The `foldBinaryOp` method identifies binary operations (e.g., `+`, `-`, `*`, `/`, etc.) where both operands are constants.
- The method evaluates the operation and replaces the expression with a single constant node representing the result.
- It handles both integer and boolean operations, ensuring correctness for all supported operators.

---

### Implementation Details

- Each optimization is implemented as a separate visitor method (`visitAssignExpr`, `visitVarRef`, and `foldBinaryOp`).
- A boolean flag can be used to track whether any changes were made during a pass, allowing the optimizations to be applied iteratively until a fixed point is reached.
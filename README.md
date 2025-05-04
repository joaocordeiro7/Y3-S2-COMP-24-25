# Compiler Project

## Optimizations Implemented

### 1. Register Allocation

- The `--r=<n>` option controls the register allocation during the compilation process:
- **n ≥ 1**: The compiler attempts to use at most `<n>` local variables when generating Jasmin instructions. If the number of required variables exceeds `<n>`, the compiler aborts, reports an error, and indicates the minimum number of JVM local variables required. The mapping between the local variables of each method and the corresponding JVM local variables is reported.
- **n = 0**: The compiler minimizes the number of local variables used. The mapping between the local variables of each method and the corresponding JVM local variables is reported.
- **n = -1**: The compiler uses the same number of variables as in the OLLIR representation. This is the default behavior.

- **Data-Flow Analysis**: We implemented a liveness analysis algorithm to calculate the lifetime of variables. This is done using the `computeLiveness` method in the `LivenessAnalyzer` class, which identifies live variables at each program point.
- **Interference Graph**: An interference graph is constructed using the `InterferenceGraph` class. Nodes represent variables, and edges indicate conflicts (i.e., variables that cannot share the same register).
- **Graph Coloring**: The `colorGraph` method in the `RegisterAllocator` class applies a graph coloring algorithm to assign registers to variables while respecting the constraints imposed by the `--r=<n>` option.
- **Error Handling**: If the graph coloring algorithm cannot allocate registers within the specified limit (`n ≥ 1`), the compiler reports an error using the `reportAllocationError` method, which also provides the minimum number of registers required.
- **Integration**: The register allocation logic is integrated into the `optimize` phase of the compilation pipeline, updating the OLLIR representation with the assigned registers before generating Jasmin code.

---

### 2. Constant Propagation

- The `visitAssignExpr` method identifies assignments where the right-hand side is a constant (e.g., an integer or boolean literal).
- These constants are stored in a `Map` (`constants`) that tracks the variable name and its constant value.
- The `visitVarRef` method replaces occurrences of variables with their constant values if they are found in the `constants` map.
- If a variable is reassigned or invalidated (e.g., inside a loop), it is removed from the `constants` map to ensure correctness.

---

### 3. Constant Folding

- The `foldBinaryOp` method identifies binary operations (e.g., `+`, `-`, `*`, `/`, etc.) where both operands are constants.
- The method evaluates the operation and replaces the expression with a single constant node representing the result.
- It handles both integer and boolean operations, ensuring correctness for all supported operators.
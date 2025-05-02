package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;

import java.util.*;

public class RegisterAllocator {

    private final int maxRegisters;
    private final InterferenceGraph graph;
    private final Map<String, Integer> registerMap = new HashMap<>();

    public RegisterAllocator(InterferenceGraph graph, int maxRegisters) {
        this.graph = graph;
        this.maxRegisters = maxRegisters;
    }

    public Map<String, Integer> allocate(Method method) {
        Stack<String> stack = new Stack<>();
        Set<String> removed = new HashSet<>();

        Map<String, Set<String>> tempGraph = new HashMap<>();
        for (String var : graph.getVariables()) {
            if (var.equals("this") || method.getParams().stream().anyMatch(p -> ((Operand)p).getName().equals(var)))
                continue;
            tempGraph.put(var, new HashSet<>(graph.getNeighbors(var)));
        }

        // simplify
        while (removed.size() < tempGraph.size()) {
            boolean found = false;
            for (String var : tempGraph.keySet()) {
                if (removed.contains(var)) continue;

                long degree = tempGraph.get(var).stream().filter(n -> !removed.contains(n)).count();
                if (degree < maxRegisters || maxRegisters <= 0) {
                    stack.push(var);
                    removed.add(var);
                    found = true;
                    break;
                }
            }

            if (!found) {
                // Spill: pick any remaining node
                for (String var : tempGraph.keySet()) {
                    if (!removed.contains(var)) {
                        stack.push(var);
                        removed.add(var);
                        break;
                    }
                }
            }
        }

        // color phase
        while (!stack.isEmpty()) {
            String var = stack.pop();
            Set<Integer> usedRegs = new HashSet<>();
            for (String neighbor : graph.getNeighbors(var)) {
                if (registerMap.containsKey(neighbor)) {
                    usedRegs.add(registerMap.get(neighbor));
                }
            }

            int reg = 0;
            while (usedRegs.contains(reg)) reg++;

            if (maxRegisters > 0 && reg >= maxRegisters) {
                throw new RuntimeException("Need more than " + maxRegisters + " registers!");
            }

            registerMap.put(var, reg);
        }
        
        return registerMap;
    }
}

package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.Descriptor;
import org.specs.comp.ollir.inst.Instruction;

import java.util.*;

public class InterferenceGraph {

    private final Map<String, Set<String>> graph = new HashMap<>();

    public InterferenceGraph(List<Instruction> instructions, LivenessAnalyzer analyzer, Map<String, Descriptor> varTable) {
        buildGraph(instructions, analyzer, varTable);
    }

    private void buildGraph(List<Instruction> instructions, LivenessAnalyzer analyzer, Map<String, Descriptor> varTable) {
        for (Instruction instr : instructions) {
            Set<String> outSet = analyzer.getOut(instr);
            Set<String> defSet = analyzer.getDef(instr);

            // union of DEF and OUT sets
            Set<String> unionSet = new HashSet<>(outSet);
            unionSet.addAll(defSet);

            for (String var1 : unionSet) {
                addNode(var1);
                for (String var2 : unionSet) {
                    if (!var1.equals(var2)) {
                        addEdge(var1, var2);
                    }
                }
            }
        }

        for (var entry : varTable.keySet()) {
            addNode(entry);
        }
    }

    public Set<String> getNeighbors(String var) {
        return graph.getOrDefault(var, Collections.emptySet());
    }

    public Set<String> getVariables() {
        return graph.keySet();
    }

    public int getDegree(String var) {
        return graph.getOrDefault(var, Collections.emptySet()).size();
    }

    public void printGraph() {
        System.out.println("\nInterference Graph:");
        for (var entry : graph.entrySet()) {
            System.out.println("  " + entry.getKey() + " -> " + entry.getValue());
        }
    }

    private void addNode(String node) {
        graph.putIfAbsent(node, new HashSet<>());
    }

    private void addEdge(String node1, String node2) {
        graph.putIfAbsent(node1, new HashSet<>());
        graph.putIfAbsent(node2, new HashSet<>());
        graph.get(node1).add(node2);
        graph.get(node2).add(node1);
    }
}

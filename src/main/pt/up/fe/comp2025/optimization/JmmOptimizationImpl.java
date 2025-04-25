package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.Descriptor;
import org.specs.comp.ollir.VarScope;
import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;

import java.util.Collections;
import java.util.Map;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {

        // Create visitor that will generate the OLLIR code
        var visitor = new OllirGeneratorVisitor(semanticsResult.getSymbolTable());

        // Visit the AST and obtain OLLIR code
        var ollirCode = visitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOLLIR:\n\n" + ollirCode);
        System.out.println("\nTREE:\n\n" + semanticsResult.getRootNode().toTree());


        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult optimize(JmmSemanticsResult semanticsResult) {
        var config = semanticsResult.getConfig();
        boolean doOptimize = Boolean.parseBoolean(config.getOrDefault("optimize", "false"));

        if (!doOptimize) {
            //System.out.println("\nOriginal AST:\n\n" + semanticsResult.getRootNode().toTree());
            return semanticsResult;
        }

        var optimizationVisitor = new AstOptimizationVisitor(semanticsResult.getSymbolTable());
        optimizationVisitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOptimized AST:\n\n" + semanticsResult.getRootNode().toTree());

        return semanticsResult;
    }

    @Override
    public OllirResult optimize(OllirResult ollirResult) {
        String maxRegStr = ollirResult.getConfig().getOrDefault("registerAllocation", "-1");
        int maxRegisters = Integer.parseInt(maxRegStr);

        if (maxRegisters == -1) {
            return ollirResult;
        }

        var classUnit = ollirResult.getOllirClass();

        for (var method : classUnit.getMethods()) {
            if (method.isConstructMethod()) continue;

            LivenessAnalyzer liveness = new LivenessAnalyzer(method.getInstructions());
            InterferenceGraph graph = new InterferenceGraph(method.getInstructions(), liveness, method.getVarTable());

            RegisterAllocator allocator = new RegisterAllocator(graph, maxRegisters);
            Map<String, Integer> registerMap = allocator.allocate(method);

            long usedRegs = registerMap.values().stream().distinct().count();
            if (maxRegisters > 0 && usedRegs > maxRegisters) {
                throw new RuntimeException("Register allocation failed: required " + usedRegs + ", limit = " + maxRegisters);
            }

            int offset = method.isStaticMethod() ? 0 : 1;
            offset += method.getParams().size();
            final int finalOffset = offset;

            registerMap.forEach((varName, reg) -> {
                Descriptor descriptor = method.getVarTable().get(varName);

                if (descriptor == null || descriptor.getScope() != VarScope.LOCAL) {
                    return;
                }

                descriptor.setVirtualReg(reg + finalOffset);
            });
        }

        return ollirResult;
    }

}

package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;

import java.util.Collections;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {

        // Create visitor that will generate the OLLIR code
        var visitor = new OllirGeneratorVisitor(semanticsResult.getSymbolTable());

        // Visit the AST and obtain OLLIR code
        var ollirCode = visitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOLLIR:\n\n" + ollirCode);
        //System.out.println("\nTREE:\n\n" + semanticsResult.getRootNode().toTree());


        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult optimize(JmmSemanticsResult semanticsResult) {
        var config = semanticsResult.getConfig();
        boolean doOptimize = Boolean.parseBoolean(config.getOrDefault("optimize", "false"));

        if (!doOptimize) {
            System.out.println("\nOriginal AST:\n\n" + semanticsResult.getRootNode().toTree());
            return semanticsResult;
        }

        var optimizationVisitor = new AstOptimizationVisitor(semanticsResult.getSymbolTable());
        optimizationVisitor.visit(semanticsResult.getRootNode());

        System.out.println("\nOptimized AST:\n\n" + semanticsResult.getRootNode().toTree());

        return semanticsResult;
    }

    @Override
    public OllirResult optimize(OllirResult ollirResult) {

        //TODO: Do your OLLIR-based optimizations here

        return ollirResult;
    }


}

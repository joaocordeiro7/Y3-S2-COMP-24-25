package pt.up.fe.comp2025.symboltable;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static pt.up.fe.comp2025.ast.Kind.*;

public class JmmSymbolTableBuilder {

    // In case we want to already check for some semantic errors during symbol table building.
    private List<Report> reports;

    public List<Report> getReports() {
        return reports;
    }

    private static Report newError(JmmNode node, String message) {
        return Report.newError(
                Stage.SEMANTIC,
                node.getLine(),
                node.getColumn(),
                message,
                null);
    }

    public JmmSymbolTable build(JmmNode root) {

        reports = new ArrayList<>();

        // TODO: After your grammar supports more things inside the program (e.g., imports) you will have to change this
        var classDecl = root.getChildren(CLASS_DECL).stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Expected a class declaration found in the AST."));
        String className = classDecl.get("className");
        String parentClass =  classDecl.hasAttribute("parentClass") ? classDecl.get("parentClass") : null;
        var fields = buildFields(classDecl);
        var methods = buildMethods(classDecl);
        var returnTypes = buildReturnTypes(classDecl);
        var params = buildParams(classDecl);
        var locals = buildLocals(classDecl);
        var imports = buildImports(root);

        return new JmmSymbolTable(className, parentClass, fields, methods, returnTypes, params, locals, imports);
    }

    private List<Symbol> buildFields(JmmNode classDecl) {
        List<Symbol> fields = new ArrayList<>();

        for (var varDecl : classDecl.getChildren("VarDecl")) { // Look for field declarations
            var name = varDecl.get("name");
            var typeNode = varDecl.getChild(0); // The type is the first child

            var type = TypeUtils.convertType(typeNode); // Convert typeNode to a Type object
            fields.add(new Symbol(type, name));
        }

        return fields;
    }


    private Map<String, Type> buildReturnTypes(JmmNode classDecl) {
        Map<String, Type> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");
            if (method.getKind().equals("MainMethodDecl")) {
                map.put(name, new Type("void", false));
                continue;
            }
            var returnTypeNode = method.getChild(0);
            var returnType = TypeUtils.convertType(returnTypeNode);
            map.put(name, returnType);
        }

        return map;
    }


    private Map<String, List<Symbol>> buildParams(JmmNode classDecl) {
        Map<String, List<Symbol>> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");

            var params = method.getChildren("Param").stream()
                    .map(param -> {
                        var typeNode = param.getChild(0); // First child is the type
                        var type = TypeUtils.convertType(typeNode); // Convert type
                        var paramName = param.get("name"); // Get name
                        return new Symbol(type, paramName);
                    })
                    .toList();

            map.put(name, params);
        }

        return map;
    }
    private Map<String, List<Symbol>> buildLocals(JmmNode classDecl) {
        var map = new HashMap<String, List<Symbol>>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("name");

            var locals = method.getChildren(VAR_DECL).stream()
                    .map(varDecl -> {
                        var typeNode = varDecl.getChild(0); // First child of VarDecl is the TypeStmt
                        var type = TypeUtils.convertType(typeNode);
                        return new Symbol(type, varDecl.get("name"));
                    })
                    .toList();

            map.put(name, locals);
        }

        return map;
    }

    private List<String> buildMethods(JmmNode classDecl) {

        var methods = classDecl.getChildren(METHOD_DECL).stream()
                .map(method -> method.get("name"))
                .toList();

        return methods;
    }

    private List<String> buildImports(JmmNode root) {
        List<String> imports = new ArrayList<>();

        for (var importNode : root.getChildren("ImportStmt")) {
            var importPath = String.join(".", importNode.get("packageName"));
            imports.add(importPath);
        }

        return imports;
    }

}

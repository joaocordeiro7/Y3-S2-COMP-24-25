package pt.up.fe.comp2025.symboltable;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.report.ReportType;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp.jmm.ast.JmmNode;

import java.util.*;

import static pt.up.fe.comp2025.ast.Kind.*;

public class JmmSymbolTableBuilder {

    private List<Report> reports;

    public List<Report> getReports() {
        return reports;
    }

    public JmmSymbolTable build(JmmNode root) {

        reports = new ArrayList<>();

        // Get the class declaration node
        var classDecl = root.getChildren(CLASS_DECL).stream().findFirst().orElseThrow(
                () -> new IllegalArgumentException("Expected a class declaration found in the AST."));

        // Fetch imports from the AST
        var imports = buildImports(root);

        // Get the class declaration parameters
        String className = classDecl.get("className");
        String parentClass =  classDecl.hasAttribute("parentClass") ? classDecl.get("parentClass") : null;

        // Fetch class elements
        var fields = buildFields(classDecl);
        var methods = buildMethods(classDecl);

        // Fetch method parameters, locals and return types
        var params = buildParams(classDecl, fields);
        var locals = buildLocals(classDecl, fields, params);
        var returnTypes = buildReturnTypes(classDecl);

        return new JmmSymbolTable(className, parentClass, fields, methods, imports, returnTypes, params, locals);
    }

    // 🔍 Fetch all fields from the AST
    private List<Symbol> buildFields(JmmNode classDecl) {
        Set<String> seenFields = new HashSet<>();
        List<Symbol> uniqueFieldsList = new ArrayList<>();

        for (JmmNode fieldNode : classDecl.getChildren(VAR_DECL)) {
            String fieldName = fieldNode.get("name");
            if (!seenFields.add(fieldName)) {
                reports.add(new Report(
                        ReportType.ERROR,
                        Stage.SEMANTIC,
                        fieldNode.getLine(),
                        fieldNode.getColumn(),
                        "Duplicate field detected: '" + fieldName + "'."));
            } else if (fieldNode.getChildren(VAR_ARGS).stream().findFirst().isPresent()) {
                reports.add(new Report(
                        ReportType.ERROR,
                        Stage.SEMANTIC,
                        fieldNode.getLine(),
                        fieldNode.getColumn(),
                        "VarArgs are not allowed in fields. Found: '" + fieldName + "'."));
            } else {
                JmmNode fieldTypeNode = fieldNode.getChildren(TYPE_STMT).stream().findFirst().orElseThrow();
                Type fieldType = TypeUtils.convertType(fieldTypeNode);
                uniqueFieldsList.add(new Symbol(fieldType, fieldName));
            }
        }

        return uniqueFieldsList;
    }

    // 🔍 Fetch all return types from the AST
    private Map<String, Type> buildReturnTypes(JmmNode classDecl) {
        Map<String, Type> returnsTable = new HashMap<>();

        for (JmmNode methodNode : classDecl.getChildren(METHOD_DECL)) {
            String methodSignature = TypeUtils.getMethodSignature(methodNode);

            if (methodNode.getKind().equals("MainMethod") || methodNode.getKind().equals("VoidMethod")) {
                returnsTable.put(methodSignature, new Type("void", false));
                continue;
            }

            if (methodNode.getChildren(VAR_ARGS).stream().findFirst().isPresent()) {
                reports.add(new Report(
                        ReportType.ERROR,
                        Stage.SEMANTIC,
                        methodNode.getLine(),
                        methodNode.getColumn(),
                        "VarArgs are not allowed as return types. Found in: '" + methodNode.get("name") + "'."));
                continue;
            }

            JmmNode returnTypeNode = methodNode.getChildren(TYPE_STMT).stream().findFirst().orElseThrow();
            Type returnType = TypeUtils.convertType(returnTypeNode);
            returnsTable.put(methodSignature, returnType);
        }

        return returnsTable;
    }

    // 🔍 Fetch all parameters from the AST
    private Map<String, List<Symbol>> buildParams(JmmNode classDecl, List<Symbol> fields) {
        Map<String, List<Symbol>> paramsTable = new HashMap<>();

        Set<String> classFields = new HashSet<>();
        for (Symbol field : fields)
            classFields.add(field.getName());

        for (JmmNode methodNode : classDecl.getChildren(METHOD_DECL)) {
            String methodSignature = TypeUtils.getMethodSignature(methodNode);

            Set<String> seenParams = new HashSet<>();
            List<Symbol> uniqueParamsList = new ArrayList<>();

            for (JmmNode paramNode : methodNode.getChildren(PARAM_DECL)) {
                String paramName = paramNode.get("name");
                if (classFields.contains(paramName)) {
                    reports.add(new Report(
                            ReportType.WARNING,
                            Stage.SEMANTIC,
                            paramNode.getLine(),
                            paramNode.getColumn(),
                            "Parameter shadows field: '" + paramName + "'."));
                }
                if (!seenParams.add(paramName)) {
                    reports.add(new Report(
                            ReportType.ERROR,
                            Stage.SEMANTIC,
                            paramNode.getLine(),
                            paramNode.getColumn(),
                            "Duplicate parameter detected: '" + paramName + "'."));
                } else {
                    JmmNode paramTypeNode = paramNode.getChild(0);
                    Type paramType = TypeUtils.convertType(paramTypeNode);
                    uniqueParamsList.add(new Symbol(paramType, paramName));
                }
            }

            paramsTable.put(methodSignature, uniqueParamsList);
        }

        return paramsTable;
    }

    // 🔍 Fetch all local variables from the AST
    private Map<String, List<Symbol>> buildLocals(JmmNode classDecl, List<Symbol> fields, Map<String, List<Symbol>> params) {
        Map<String, List<Symbol>> localsTable = new HashMap<>();

        Set<String> classFields = new HashSet<>();
        for (Symbol field : fields)
            classFields.add(field.getName());

        for (JmmNode methodNode : classDecl.getChildren(METHOD_DECL)) {
            Set<String> seenLocals = new HashSet<>();
            List<Symbol> uniqueLocalsList = new ArrayList<>();
            String methodSignature = TypeUtils.getMethodSignature(methodNode);

            Set<String> methodParams = new HashSet<>();
            for (Symbol param : params.get(methodSignature))
                methodParams.add(param.getName());

            List<JmmNode> methodVarDecls = new ArrayList<>();
            methodVarDecls.addAll(methodNode.getChildren(VAR_DECL));
            methodVarDecls.addAll(TypeUtils.collectBlockVarDecls(methodNode));

            for (JmmNode localNode : methodVarDecls) {
                String localName = localNode.get("name");
                if (classFields.contains(localName)) {
                    reports.add(new Report(
                            ReportType.WARNING,
                            Stage.SEMANTIC,
                            localNode.getLine(),
                            localNode.getColumn(),
                            "Local variable shadows a class field: '" + localName + "'."));
                }
                if (methodParams.contains(localName)) {
                    reports.add(new Report(
                            ReportType.ERROR,
                            Stage.SEMANTIC,
                            localNode.getLine(),
                            localNode.getColumn(),
                            "Local variable shadows a method parameter: '" + localName + "'."));
                    continue;
                }
                if (!seenLocals.add(localName)) {
                    reports.add(new Report(
                            ReportType.ERROR,
                            Stage.SEMANTIC,
                            localNode.getLine(),
                            localNode.getColumn(),
                            "Duplicate local variable detected: '" + localName + "'."));
                } else if (localNode.getChildren(VAR_ARGS).stream().findFirst().isPresent()) {
                    reports.add(new Report(
                            ReportType.ERROR,
                            Stage.SEMANTIC,
                            localNode.getLine(),
                            localNode.getColumn(),
                            "VarArgs are not allowed as local variables. Found in: '" + localName + "'."));
                } else {
                    JmmNode localTypeNode = localNode.getChildren(TYPE_STMT).stream().findFirst().orElseThrow();
                    Type localType = TypeUtils.convertType(localTypeNode);
                    uniqueLocalsList.add(new Symbol(localType, localName));
                }
            }

            localsTable.put(methodSignature, uniqueLocalsList);
        }

        return localsTable;
    }

    // 🔍 Fetch all methods from the AST
    private List<String> buildMethods(JmmNode classDecl) {
        Set<String> seenSignatures = new HashSet<>();
        List<String> uniqueMethodsList = new ArrayList<>();

        for (JmmNode methodNode : classDecl.getChildren(METHOD_DECL)) {
            String methodSignature = TypeUtils.getMethodSignature(methodNode);
            if (!seenSignatures.add(methodSignature)) {
                reports.add(new Report(
                        ReportType.ERROR,
                        Stage.SEMANTIC,
                        methodNode.getLine(),
                        methodNode.getColumn(),
                        "Duplicate method detected: '" + methodNode.get("name") + "'."));
            } else {
                uniqueMethodsList.add(methodSignature);
            }
        }

        return uniqueMethodsList;
    }

    // 🔍 Fetch all imports from the AST
    private List<String> buildImports(JmmNode root) {
        Set<String> seenImports = new HashSet<>();
        List<String> uniqueImportsList = new ArrayList<>();

        for (JmmNode importNode : root.getChildren(IMPORT_DECL)) {
            String importPath = importNode.get("packageName")
                                    .replace(", ", ".")
                                    .replace("[", "")
                                    .replace("]", "");

            String importName = importPath.substring(importPath.lastIndexOf('.') + 1);

            if (uniqueImportsList.contains(importPath)) {
                reports.add(new Report(
                        ReportType.WARNING,
                        Stage.SEMANTIC,
                        importNode.getLine(),
                        importNode.getColumn(),
                        "Duplicate import detected: '" + importName + "'. "
                ));
            } else if (!seenImports.add(importName)) {
                reports.add(new Report(
                        ReportType.ERROR,
                        Stage.SEMANTIC,
                        importNode.getLine(),
                        importNode.getColumn(),
                        "Import with the same name already exists: '" + importName + "'. "
                ));
            } else {
                uniqueImportsList.add(importPath);
            }
        }

        return uniqueImportsList;
    }
}

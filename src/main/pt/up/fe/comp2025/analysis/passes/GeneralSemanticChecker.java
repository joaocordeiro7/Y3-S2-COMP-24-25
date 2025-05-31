package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;

import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.List;

public class GeneralSemanticChecker extends AnalysisVisitor {

    private String currentMethod;
    private int returnStmtCount = 0;

    @Override
    public void buildVisitor() {
        // Variable Declaration
        addVisit(Kind.PARAM_DECL, this::visitVarDeclStmt);
        addVisit(Kind.VAR_DECL_STMT, this::visitVarDeclStmt);
        // Assignments
        addVisit(Kind.ASSIGN_EXPR, this::visitAssignment);
        addVisit(Kind.ASSIGN_STMT, this::visitAssignment);
        addVisit(Kind.ARRAY_ASSIGN, this::visitArrayAssignStmt);
        // Method Declaration
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        // Statements
        addVisit(Kind.IF_STMT, this::visitIfStmt);
        addVisit(Kind.WHILE_STMT, this::visitWhileStmt);
        addVisit(Kind.RETURN_STMT, this::visitReturnStmt);
        // Expressions depending on the context
        addVisit(Kind.THIS_EXPR, this::visitThisExpr);
        addVisit(Kind.VAR_REF, this::visitVarRefExpr);
    }

    /* VARIABLE DECLARATION SECTION */

    // 🔍 Check variable declarations
    private Void visitVarDeclStmt(JmmNode varDecl, SymbolTable table) {
        // Get the variable name
        var varName = varDecl.get("name");

        // Check if the variable is of type void
        if (varDecl.getChild(0).getKind().equals("VoidType")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varDecl.getLine(),
                    varDecl.getColumn(),
                    "Variable cannot be of type void.",
                    null)
            );
        }

        // Check if the variable name is a reserved keyword
        if (TypeUtils.isReservedKeyword(varName)) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varDecl.getLine(),
                    varDecl.getColumn(),
                    "Variable name cannot be a reserved keyword.",
                    null)
            );
        }

        return null;
    }

    /* ASSIGNMENT SECTION */

    // 🔍 Check assignment expressions
    private Void visitAssignment(JmmNode assignStmt, SymbolTable table) {
        JmmNode varRef = assignStmt.getChild(0);
        JmmNode assignExpr = assignStmt.getChild(1);

        TypeUtils TU = new TypeUtils(table);

        Type varType = TU.getExprType(varRef);
        Type exprType = TU.getExprType(assignExpr);

        // Handle array access on the right-hand side
        if (assignExpr.getKind().equals("ArrayAccess")) {
            JmmNode arrayNode = assignExpr.getChild(0);
            Type arrayType = TU.getExprType(arrayNode);

            // Ensure the array type matches the variable type
            if (!arrayType.getName().equals(varType.getName()) || !arrayType.isArray()) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        assignStmt.getLine(),
                        assignStmt.getColumn(),
                        "Cannot assign an element of type '" + arrayType.getName() + "' to a variable of type '" + varType.getName() + "'.",
                        null)
                );
            }

            return null;
        }

        // Assume that imported material is error free
        if (exprType.getName().equals("imported")) return null;

        // Check if the variable is the same type as the expression
        if (!varType.equals(exprType)) {
            // Check if is parent child relation
            if (!(exprType.getName().equals(table.getClassName()) && varType.getName().equals(table.getSuper()))) {
                // Check if both types are imported
                boolean varIsImported = false, exprIsImported = false;

                for (String importName : table.getImports()) {
                    String className = importName.substring(importName.lastIndexOf('.') + 1);
                    if (className.equals(varType.getName())) varIsImported = true;
                    if (className.equals(exprType.getName())) exprIsImported = true;
                }

                if (!(varIsImported && exprIsImported)) {
                    // Report error if types are not imported
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            assignStmt.getLine(),
                            assignStmt.getColumn(),
                            "Cannot assign a " + exprType.getName() + " to a " + varType.getName(),
                            null)
                    );
                } else {
                    // Throw a warning if the types are imported
                    addReport(Report.newWarn(
                            Stage.SEMANTIC,
                            assignStmt.getLine(),
                            assignStmt.getColumn(),
                            "Cannot verify validity of imported types.",
                            null)
                    );
                }
            }
        }

        return null;
    }

    // 🔍 Check array assignments
    private Void visitArrayAssignStmt(JmmNode arrayAssign, SymbolTable table) {
        return null;
    }

    /* METHOD DECLARATION SECTION */

    // 🔍 Check method declarations
    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table) {
        // Set the current method
        returnStmtCount = 0;
        currentMethod = TypeUtils.getMethodSignature(methodDecl);

        // Get the method parameters
        var paramList = methodDecl.getChildren("ParamDecl");

        List<JmmNode> params = methodDecl.getChildren("ParamDecl");
        if (!params.isEmpty()) {
            var lastParam = params.get(params.size() - 1);
            if (lastParam.getChild(0).getKind().equals("VarArgs")) {
                methodDecl.putObject("isVarargs", true);
            }
        }

        // Check if a VarArgs parameter appears in the middle of the parameter list
        for (int i = 0; i < paramList.size() - 1; i++) {
            if (paramList.get(i).getChild(0).getKind().equals("VarArgs")) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        paramList.get(i).getLine(),
                        paramList.get(i).getColumn(),
                        "Varargs parameter must be the last parameter in the method.",
                        null)
                );
            }
        }

        // Check if the method is the main method
        if (methodDecl.get("name").equals("main")) {
            // Check if main method has a void return type
            if (!methodDecl.getChildren().isEmpty() && methodDecl.getChild(0).getKind().equals("TypeStmt")) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodDecl.getLine(),
                        methodDecl.getColumn(),
                        "Main method must have a void return type.",
                        null)
                );
            }
        } else { // Non-main methods
            // Check if method has a return type
            if (methodDecl.getChild(0).getKind().equals("TypeStmt")) { // Non-void methods
                // Check if method has a return statement
                if (methodDecl.getChildren().stream().noneMatch(child -> child.getKind().equals("ReturnStmt"))) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodDecl.getLine(),
                            methodDecl.getColumn(),
                            "Method must have a return statement.",
                            null)
                    );
                }
            } else { // Void methods
                // Check if method has a return statement
                if (methodDecl.getChildren().stream().anyMatch(child -> child.getKind().equals("ReturnStmt"))) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodDecl.getLine(),
                            methodDecl.getColumn(),
                            "Void method cannot have a return statement.",
                            null)
                    );
                }
            }
        }

        return null;
    }

    /* STATEMENTS SECTION */

    // 🔍 Check if statements
    private Void visitIfStmt(JmmNode ifStmt, SymbolTable table) {
        JmmNode condition = ifStmt.getChild(0);
        JmmNode thenStmt = ifStmt.getChild(1);

        TypeUtils TU = new TypeUtils(table);
        Type conditionType = TU.getExprType(condition);

        // Check if condition is a boolean expression
        if (!(conditionType.getName().equals("boolean"))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "Condition must be a boolean expression.",
                    null)
            );
        }

        // Check if the "then" statements is present
        if (thenStmt.getChildren().isEmpty()) {
            addReport(Report.newWarn(
                    Stage.SEMANTIC,
                    ifStmt.getLine(),
                    ifStmt.getColumn(),
                    "If statement must have a then statement.",
                    null)
            );
        }

        return null;
    }

    // 🔍 Check while statements
    private Void visitWhileStmt(JmmNode whileStmt, SymbolTable table) {
        JmmNode condition = whileStmt.getChild(0);
        JmmNode blockStmt = whileStmt.getChild(1);

        TypeUtils TU = new TypeUtils(table);
        Type conditionType = TU.getExprType(condition);

        // Check if block statement is not empty
        if (blockStmt.getChildren().isEmpty()) {
            addReport(Report.newWarn(
                    Stage.SEMANTIC,
                    whileStmt.getLine(),
                    whileStmt.getColumn(),
                    "While statement must have a block statement.",
                    null)
            );
        }

        // Check if condition is not an array
        if (conditionType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "Condition cannot be an array.",
                    null)
            );
        }

        // Check if condition is a boolean expression
        if (!(conditionType.getName().equals("boolean"))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "Condition must be a boolean expression.",
                    null)
            );
        }

        // Check if condition is always true
        if (condition.getKind().equals("BooleanLiteral") && condition.get("value").equals("true")) {
            addReport(Report.newWarn(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "While loop condition is always true.",
                    null)
            );
        }

        return null;
    }

    // 🔍 Check return type validity
    private Void visitReturnStmt(JmmNode returnStmt, SymbolTable table) {
        // Check if the return statement is inside a method
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        // Check if return statement is empty and method is void
        boolean hasReturnExpr = !returnStmt.getChildren().isEmpty();
        boolean isVoidMethod = table.getReturnType(currentMethod).getName().equals("void");

        if (isVoidMethod) {
            if (hasReturnExpr) {
                // If the method is void, it cannot have a return statement with an expression
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        returnStmt.getLine(),
                        returnStmt.getColumn(),
                        "Void method cannot have a return statement with an expression.",
                        null)
                );
            }
            return null;
        } else if (!hasReturnExpr) {
            // If the method is not void, it must have a return statement with an expression
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    returnStmt.getLine(),
                    returnStmt.getColumn(),
                    "Non-void method must have a return statement with an expression.",
                    null)
            );
            return null;
        }

        // Check for multiple return statements in a method
        boolean inConditional = false;
        JmmNode parentNode = returnStmt.getParent();
        while (parentNode != null &&
                !parentNode.getKind().equals("MethodDeclaration") &&
                !parentNode.getKind().equals("MainMethod")) {
            if (parentNode.getKind().equals("IfStmt") || parentNode.getKind().equals("WhileStmt")) {
                inConditional = true;
                break;
            }
            parentNode = parentNode.getParent();
        }
        if (!inConditional) {
            returnStmtCount++;
            if (returnStmtCount > 1) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        returnStmt.getLine(),
                        returnStmt.getColumn(),
                        "Multiple return statements in a method are not allowed.",
                        null)
                );
            }
        }

        // Initialize the TypeUtils class
        TypeUtils TU = new TypeUtils(table);

        // Get the return expression and the expected return type
        var returnExpr = returnStmt.getChild(0);
        var expectedReturnType = table.getReturnType(currentMethod);

        // Check if the return expression is an array access
        if (returnExpr.getKind().equals("ArrayAccess")) {
            // Get the array expression
            var arrayExpr = returnExpr.getChild(0);

            // Get the type of the array expression
            var arrayType = TU.getExprType(arrayExpr);

            // Check if the array type is the same as the expected return type
            if (!arrayType.getName().equals(expectedReturnType.getName())) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        returnStmt.getLine(),
                        returnStmt.getColumn(),
                        "Cannot return an array of type '" + arrayType.getName() + "' in a method that returns '" + expectedReturnType.getName() + "'.",
                        null)
                );
            }
        } else {
            // Check return statement type
            var returnType = TU.getExprType(returnExpr);

            // Checks if return statement has an imported asset
            if (!returnType.getName().equals("imported")) {
                // Check if return type matches method return type
                if (!expectedReturnType.equals(returnType)) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            returnStmt.getLine(),
                            returnStmt.getColumn(),
                            "Return type '" + returnType.getName() + "' does not match method return type '" + expectedReturnType.getName() + "'.",
                            null)
                    );
                }
            }
        }

        return null;
    }

    /* EXPRESSIONS SECTION */

    // 🔍 Check THIS expressions
    private Void visitThisExpr(JmmNode thisExpr, SymbolTable table) {
        // Check if the "THIS" expression is inside a method
        if (currentMethod == null) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    thisExpr.getLine(),
                    thisExpr.getColumn(),
                    "Cannot use 'this' outside of a method.",
                    null)
            );
        }

        // Get parent method declaration node
        JmmNode parentNode = thisExpr.getParent();
        do {
            if (parentNode.getKind().equals("MethodDeclaration") ||
                parentNode.getKind().equals("MainMethod")) break;
            parentNode = parentNode.getParent();
        } while (parentNode != null);

        // MethodDecl must be found
        assert parentNode != null;

        // Check if method is static
        if (parentNode.get("isStatic").equals("true")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    thisExpr.getLine(),
                    thisExpr.getColumn(),
                    "Cannot use 'this' in a static method.",
                    null)
            );
        }

        return null;
    }

    // 🔍 Check variable reference expressions
    private Void visitVarRefExpr(JmmNode varRefExpr, SymbolTable table) {
        // Check if the return statement is inside a method
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        String varName = varRefExpr.get("name");

        // Check if the current method is static
        JmmNode currentMethodNode = varRefExpr;
        while (currentMethodNode != null &&
                !currentMethodNode.getKind().equals("MethodDeclaration") &&
                !currentMethodNode.getKind().equals("MainMethod")) {
            currentMethodNode = currentMethodNode.getParent();
        }
        boolean isStatic = currentMethodNode != null &&
                currentMethodNode.hasAttribute("isStatic") &&
                currentMethodNode.get("isStatic").equals("true");

        if (isStatic && table.getFields().stream().anyMatch(field -> field.getName().equals(varName))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    varRefExpr.getLine(),
                    varRefExpr.getColumn(),
                    "Cannot access a field '" + varName + "' from a static method.",
                    null)
            );
        }

        // Check if variable is a library import
        for (String importName : table.getImports()) {
            String className = importName.substring(importName.lastIndexOf('.') + 1);
            if (className.equals(varName)) return null;
        }

        // Check if variable exists in local scope
        if (table.getParameters(currentMethod).stream().anyMatch(param -> param.getName().equals(varName)) ||
                table.getLocalVariables(currentMethod).stream().anyMatch(varDecl -> varDecl.getName().equals(varName)) ||
                    table.getFields().stream().anyMatch(field -> field.getName().equals(varName))) {
            return null;
        }

        // Report error if not found
        addReport(Report.newError(
                Stage.SEMANTIC,
                varRefExpr.getLine(),
                varRefExpr.getColumn(),
                "Variable '" + varName + "' does not exist.",
                null)
        );

        return null;
    }
}

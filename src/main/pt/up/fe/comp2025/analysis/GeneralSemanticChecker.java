package pt.up.fe.comp2025.analysis;

import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;

import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.Objects;

public class GeneralSemanticChecker extends AnalysisVisitor {

    private String currentMethod;

    @Override
    public void buildVisitor() {
        // Variable Declaration
        addVisit(Kind.VAR_DECL, this::visitVarDeclStmt);
        // Method Declaration
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        // Statements
        addVisit(Kind.IF_STMT, this::visitIfStmt);
        addVisit(Kind.WHILE_STMT, this::visitWhileStmt);
        addVisit(Kind.ARRAY_ASSIGN, this::visitArrayAssign);
        addVisit(Kind.RETURN_STMT, this::visitReturnStmt);
        // Expressions
        addVisit(Kind.NEW_ARRAY, this::visitNewArrayExpr);
        addVisit(Kind.ARRAY_ACCESS, this::visitArrayAccessExpr);
        addVisit(Kind.METHOD_CALL, this::visitMethodCall);
        addVisit(Kind.LENGTH_EXPR, this::visitLengthExpr);
        // addVisit(Kind.THIS_EXPR, this::visitThisExpr); TODO: Implement this if necessary
        addVisit(Kind.NOT_EXPR, this::visitNotExpr);
        addVisit(Kind.BINARY_OP, this::visitBinaryOp);
        addVisit(Kind.ASSIGN_EXPR, this::visitAssignExpr);
        addVisit(Kind.ARRAY_EXPR, this::visitArrayExpr);
        addVisit(Kind.VAR_REF, this::visitVarRefExpr);
    }

    /* VARIABLE DECLARATION SECTION */

    private Void visitVarDeclStmt(JmmNode node, SymbolTable symbolTable) {
        return null;
    }

    /* METHOD DECLARATION SECTION */

    // 🔍 Check method declarations
    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table) {
        currentMethod = methodDecl.get("name");

        var paramList = methodDecl.getChildren("ParamDecl");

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

        // Check if main method has a void return type
        if (methodDecl.get("name").equals("main")) {
            if (!methodDecl.getChildren().isEmpty() && methodDecl.getChild(0).getKind().equals("TypeStmt")) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodDecl.getLine(),
                        methodDecl.getColumn(),
                        "Main method must have a void return type.",
                        null)
                );
            }
        } else {
            // Non-void methods
            if (methodDecl.getChild(0).getKind().equals("TypeStmt")) {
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
        JmmNode elseStmt = ifStmt.getChild(2);

        TypeUtils TU = new TypeUtils(table);
        Type conditionType = TU.getExprType(condition);

        // Check if condition is a boolean expression
        if (!(conditionType.getName().equals("boolean") || conditionType.getName().equals("int"))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "Condition must be a boolean expression.",
                    null)
            );
        }

        // Check if then and else statements are present
        if (thenStmt.getChildren().isEmpty() && elseStmt.getChildren().isEmpty()) {
            addReport(Report.newError(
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
            addReport(Report.newError(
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
        if (!(conditionType.getName().equals("boolean") || conditionType.getName().equals("int"))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "Condition must be a boolean expression.",
                    null)
            );
        }

        return null;
    }

    // 🔍 Check array assignments statements
    private Void visitArrayAssign(JmmNode arrayAssignStmt, SymbolTable table) {
        return null;
    }

    // 🔍 Check return type validity
    private Void visitReturnStmt(JmmNode returnStmt, SymbolTable table) {
        // Check if the return statement is inside a method
        if (currentMethod == null) return null;

        // Get the return expression and the expected return type
        var returnExpr = returnStmt.getChild(0);
        var expectedReturnType = table.getReturnType(currentMethod);

        // Initialize the TypeUtils class
        TypeUtils TU = new TypeUtils(table);

        // Check if the return expression is an array access
        if (returnExpr.getKind().equals("ArrayAccess")) {
            // Get the array and index expressions
            var arrayExpr = returnExpr.getChild(0);
            var indexExpr = returnExpr.getChild(1);

            // Check if the index expression is an integer
            if (!indexExpr.getKind().equals("IntegerLiteral")) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        returnStmt.getLine(),
                        returnStmt.getColumn(),
                        "Array index must be an integer.",
                        null)
                );
            }

            // Get the type of the array expression
            var arrayType = TU.getExprType(arrayExpr);

            // Check if the array expression is an array
            if (!arrayType.isArray()) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        returnStmt.getLine(),
                        returnStmt.getColumn(),
                        "Cannot return an array access on a non-array type.",
                        null)
                );
            }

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

            if (!Objects.equals(returnType.getName(), "imported")) {
                if (returnType.getName().equals("unknown")) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            returnStmt.getLine(),
                            returnStmt.getColumn(),
                            "Cannot determine return type.",
                            null)
                    );
                }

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

    // 🔍 Check array creation expressions
    private Void visitNewArrayExpr(JmmNode newArrayExpr, SymbolTable table) {
        return null;
    }

    // 🔍 Check array access expressions
    private Void visitArrayAccessExpr(JmmNode arrayAccessExpr, SymbolTable table) {
        JmmNode varRef = arrayAccessExpr.getChild(0);
        JmmNode indexExpr = arrayAccessExpr.getChild(1);

        TypeUtils TU = new TypeUtils(table);
        Type varType = TU.getExprType(varRef);
        Type indexType = TU.getExprType(indexExpr);

        // Check if the variable exists
        if (varType.getName().equals("unknown")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    arrayAccessExpr.getLine(),
                    arrayAccessExpr.getColumn(),
                    "Variable does not exist.",
                    null)
            );
        }

        // Check if the variable is an array
        if (!varType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    arrayAccessExpr.getLine(),
                    arrayAccessExpr.getColumn(),
                    "Cannot access an index on a non-array type.",
                    null)
            );
        }

        // Check if the index is an integer
        if (!indexType.getName().equals("int")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    arrayAccessExpr.getLine(),
                    arrayAccessExpr.getColumn(),
                    "Array index must be an integer.",
                    null)
            );
        }

        return null;
    }

    // 🔍 Check method calls
    private Void visitMethodCall(JmmNode methodCall, SymbolTable table) {
        String methodName = methodCall.get("method");

        if (methodCall.getNumChildren() == 0) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Invalid method call structure: missing target object for method '" + methodName + "'.",
                    null
            ));
            return null;
        }

        JmmNode objectNode = methodCall.getChild(0);

        TypeUtils TU = new TypeUtils(table);
        Type targetType = TU.getExprType(objectNode);

        if (targetType.getName().equals("unknown")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Cannot determine type of object in method call '" + methodName + "'.",
                    null
            ));
            return null;
        }

        if (!table.getClassName().equals(targetType.getName()) && !table.getImports().contains(targetType.getName())) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Method call on unknown type '" + targetType.getName() + "'.",
                    null
            ));
            return null;
        }

        if (!table.getMethods().contains(methodName)) {
            if (!table.getImports().contains(targetType.getName())) {
                if (!(targetType.getName().equals(table.getClassName()) && table.getSuper() != null)) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodCall.getLine(),
                            methodCall.getColumn(),
                            "Method '" + methodName + "' does not exist in class '" + targetType.getName() + "'.",
                            null
                    ));
                    return null;
                }
            }
        }

        var expectedParams = table.getParameters(methodName);

        if (expectedParams != null) {
            var actualArgs = methodCall.getChildren("Expr")
                    .stream()
                    .filter(child -> !child.getKind().equals("ThisExpr"))
                    .toList();

            boolean hasVarargs = !expectedParams.isEmpty() && expectedParams.get(expectedParams.size() - 1).getType().isArray();

            int minArgs = hasVarargs ? expectedParams.size() - 1 : expectedParams.size();
            int maxArgs = hasVarargs ? Integer.MAX_VALUE : expectedParams.size();

            if (actualArgs.size() < minArgs || actualArgs.size() > maxArgs) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodCall.getLine(),
                        methodCall.getColumn(),
                        "Method '" + methodName + "' expects " + minArgs + (hasVarargs ? "+" : "") +
                                " parameters, but got " + actualArgs.size(),
                        null)
                );
            }
        }

        return null;
    }

    // 🔍 Check length expressions
    private Void visitLengthExpr(JmmNode lengthExpr, SymbolTable table) {
        return null;
    }

    // 🔍 Check ! expressions
    private Void visitNotExpr(JmmNode notExpr, SymbolTable table) {
        return null;
    }

    // 🔍 Check binary operations
    private Void visitBinaryOp(JmmNode binaryOp, SymbolTable table) {
        JmmNode left = binaryOp.getChild(0);
        JmmNode right = binaryOp.getChild(1);

        TypeUtils TU = new TypeUtils(table);

        Type leftType = TU.getExprType(left);
        Type rightType = TU.getExprType(right);

        String op = binaryOp.get("op");

        // Check if both operands are of valid types
        if (!(leftType.getName().equals(rightType.getName()))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryOp.getLine(),
                    binaryOp.getColumn(),
                    "Operator '" + op + "' cannot be applied to " + leftType.getName() + " and " + rightType.getName(),
                    null
            ));
        }

        // Check if both operands are of the same type (isArray)
        if (leftType.isArray() != rightType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryOp.getLine(),
                    binaryOp.getColumn(),
                    "Operator '" + op + "' cannot be applied to " + leftType.getName() + " and " + rightType.getName(),
                    null
            ));
        }

        return null;
    }

    // 🔍 Check assignment statements
    private Void visitAssignExpr(JmmNode assignStmt, SymbolTable table) {
        JmmNode varRef = assignStmt.getChild(0);
        JmmNode assignExpr = assignStmt.getChild(1);

        // Initialize the TypeUtils class
        TypeUtils TU = new TypeUtils(table);

        Type varType = TU.getExprType(varRef);
        Type exprType = TU.getExprType(assignExpr);

        // Check if the variable is the same type as the expression
        if (!varType.equals(exprType)) {
            if (!(exprType.getName().equals(table.getClassName()) && varType.getName().equals(table.getSuper())))
                if (!(table.getImports().contains(exprType.getName()) && table.getImports().contains(varType.getName())))
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            assignStmt.getLine(),
                            assignStmt.getColumn(),
                            "Cannot assign a " + exprType.getName() + " to a " + varType.getName(),
                            null)
                    );
        }

        // Check the expression for errors
        if (exprType.isArray()) {
            var expectedType = new Type(varType.getName(), false);

            for (var child : assignExpr.getChildren()) {
                if (!TU.getExprType(child).equals(expectedType)) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            child.getLine(),
                            child.getColumn(),
                            "Cannot assign a " + TU.getExprType(child).getName() + " to a " + expectedType.getName(),
                            null)
                    );

                    return null;
                }
            }
        }

        return null;
    }

    // 🔍 Check array expressions
    private Void visitArrayExpr(JmmNode arrayStmt, SymbolTable table) {
        return null;
    }

    // 🔍 Check undeclared variables
    private Void visitVarRefExpr(JmmNode varRefExpr, SymbolTable table) {
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        String varName = varRefExpr.get("name");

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

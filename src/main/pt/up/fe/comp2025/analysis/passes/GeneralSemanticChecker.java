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
        addVisit(Kind.RETURN_STMT, this::visitReturnStmt);
        // Expressions
        addVisit(Kind.NEW_ARRAY, this::visitNewArrayExpr);
        addVisit(Kind.NEW_OBJECT, this::visitNewObjectExpr);
        addVisit(Kind.ARRAY_ACCESS, this::visitArrayAccessExpr);
        addVisit(Kind.METHOD_CALL, this::visitMethodCall);
        addVisit(Kind.LENGTH_EXPR, this::visitLengthExpr);
        addVisit(Kind.THIS_EXPR, this::visitThisExpr);
        addVisit(Kind.NOT_EXPR, this::visitNotExpr);
        addVisit(Kind.BINARY_OP, this::visitBinaryOp);
        addVisit(Kind.ASSIGN_EXPR, this::visitAssignExpr);
        addVisit(Kind.ARRAY_EXPR, this::visitArrayExpr);
        addVisit(Kind.VAR_REF, this::visitVarRefExpr);
    }

    /* VARIABLE DECLARATION SECTION */

    // 🔍 Check variable declarations
    private Void visitVarDeclStmt(JmmNode varDecl, SymbolTable symbolTable) {
        // Get the variable name
        var varName = varDecl.get("name");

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

    /* METHOD DECLARATION SECTION */

    // 🔍 Check method declarations
    private Void visitMethodDecl(JmmNode methodDecl, SymbolTable table) {
        // Set the current method
        currentMethod = TypeUtils.getMethodSignature(methodDecl);

        // Get the method parameters
        var paramList = methodDecl.getChildren("ParamDecl");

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
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    ifStmt.getLine(),
                    ifStmt.getColumn(),
                    "If statement must have a then statement.",
                    null)
            );
        }

        // Check if condition is always true
        if (condition.getKind().equals("BooleanLiteral") && condition.get("value").equals("true")) {
            addReport(Report.newWarn(
                    Stage.SEMANTIC,
                    condition.getLine(),
                    condition.getColumn(),
                    "If statement condition is always true.",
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

    // 🔍 Check array creation expressions
    private Void visitNewArrayExpr(JmmNode newArrayExpr, SymbolTable table) {
        JmmNode sizeExpr = newArrayExpr.getChild(0);

        TypeUtils TU = new TypeUtils(table);

        Type sizeType = TU.getExprType(sizeExpr);

        // Check if the size expression is an integer
        if (!sizeType.getName().equals("int")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    newArrayExpr.getLine(),
                    newArrayExpr.getColumn(),
                    "Array size must be an integer.",
                    null)
            );
        }

        JmmNode parentNode = newArrayExpr.getParent();

        // Check context of array creation
        if (!parentNode.getKind().equals("AssignExpr") && !parentNode.getKind().equals("AssignStmt")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    newArrayExpr.getLine(),
                    newArrayExpr.getColumn(),
                    "Array creation must be assigned to a variable.",
                    null)
            );
        }

        return null;
    }

    // 🔍 Check new object expressions
    private Void visitNewObjectExpr(JmmNode newObjectExpr, SymbolTable table) {
        String className = newObjectExpr.get("className");

        // Check if object is of the file's class
        if (table.getClassName().equals(className)) return null;

        // Check if class is imported
        for (String importName : table.getImports()) {
            String importClassName = importName.substring(importName.lastIndexOf('.') + 1);
            if (importClassName.equals(className)) return null;
        }

        // Check if object is of the superclass
        if (!table.getSuper().isBlank() && table.getSuper().equals(className)) return null;

        // Object's class wasn't found
        addReport(Report.newError(
                Stage.SEMANTIC,
                newObjectExpr.getLine(),
                newObjectExpr.getColumn(),
                "Class '" + className + "' does not exist.",
                null)
        );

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
                    "Variable is not declared",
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

    // 🔍 Check method call expressions
    private Void visitMethodCall(JmmNode methodCall, SymbolTable table) {
        String methodName = methodCall.get("method");

        // Check if method call has a target object
        if (methodCall.getNumChildren() == 0) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Invalid method call structure: missing target object for method '" + methodName + "'.",
                    null
            )); return null;
        }

        TypeUtils TU = new TypeUtils(table);

        Type targetType = TU.getExprType(methodCall.getChild(0));
        String methodSignature = TU.findMethodSignature(methodCall);

        // Assume imported assets are error free
        if (targetType.getName().equals("imported")) return null;

        // Could not determine type of object
        if (targetType.getName().equals("unknown")) {
            addReport(Report.newWarn(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Cannot determine type of object in method call '" + methodName + "'.",
                    null
            )); return null;
        }

        // Check if method is declared in the class
        if (methodSignature == null) {
            // Check if method is declared in the superclass
            if (!(targetType.getName().equals(table.getClassName()) && table.getSuper() != null)) {
                // Check if method object is imported
                for (String importName : table.getImports()) {
                    String className = importName.substring(importName.lastIndexOf('.') + 1);
                    if (className.equals(targetType.getName())) return null;
                }
                // Report error if method is not found
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodCall.getLine(),
                        methodCall.getColumn(),
                        "Method '" + methodName + "' does not exist in class '" + targetType.getName() + "'.",
                        null
                )); return null;
            }
        }

        /* VarArgs Check Logic */

        var expectedParams = table.getParameters(methodSignature);

        if (expectedParams != null) {
            var actualArgs = methodCall.getChildren("Expr")
                    .stream()
                    .filter(child -> !child.getKind().equals("ThisExpr"))
                    .filter(child -> !child.getKind().equals("NewObject"))
                    .toList();

            boolean hasVarargs = !expectedParams.isEmpty() && expectedParams.getLast().getType().isArray();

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
        JmmNode object = lengthExpr.getChild(0);

        TypeUtils TU = new TypeUtils(table);

        Type objectType = TU.getExprType(object);

        // Check if the object is an array
        if (!objectType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    lengthExpr.getLine(),
                    lengthExpr.getColumn(),
                    "Cannot get length of a non-array type.",
                    null)
            );
        }

        return null;
    }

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

    // 🔍 Check ! expressions
    private Void visitNotExpr(JmmNode notExpr, SymbolTable table) {
        JmmNode expr = notExpr.getChild(0);

        TypeUtils TU = new TypeUtils(table);

        Type exprType = TU.getExprType(expr);

        // Check if the expression is a boolean
        if (!exprType.getName().equals("boolean")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    notExpr.getLine(),
                    notExpr.getColumn(),
                    "Operator '!' cannot be applied to " + exprType.getName(),
                    null
            ));
        }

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

        // Check if operands are of valid types
        if (leftType.getName().equals("unknown") || rightType.getName().equals("unknown")) return null;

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
        if (leftType.isArray() || rightType.isArray()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryOp.getLine(),
                    binaryOp.getColumn(),
                    "Arrays cannot be used in binary operations.",
                    null
            ));
        }

        return null;
    }

    // 🔍 Check assignment expressions
    private Void visitAssignExpr(JmmNode assignStmt, SymbolTable table) {
        JmmNode varRef = assignStmt.getChild(0);
        JmmNode assignExpr = assignStmt.getChild(1);

        TypeUtils TU = new TypeUtils(table);

        Type varType = TU.getExprType(varRef);
        Type exprType = TU.getExprType(assignExpr);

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

    // 🔍 Check array expressions
    private Void visitArrayExpr(JmmNode arrayStmt, SymbolTable table) {
        // Check if array expression has at least one element
        if (arrayStmt.getChildren().isEmpty()) {
            addReport(Report.newWarn(
                    Stage.SEMANTIC,
                    arrayStmt.getLine(),
                    arrayStmt.getColumn(),
                    "Array expression should have at least one element.",
                    null)
            );
        }

        JmmNode expectedType = arrayStmt.getChild(0);

        // Check if array expression has an integer literal as type
        if (!expectedType.getKind().equals("IntegerLiteral")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    expectedType.getLine(),
                    expectedType.getColumn(),
                    "Array expression must be of type integer.",
                    null)
            );
        }

        for (int i = 1; i < arrayStmt.getChildren().size(); i++) {
            JmmNode element = arrayStmt.getChild(i);

            // Check if array expression has the same type as the first element
            if (!element.getKind().equals(expectedType.getKind())) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        element.getLine(),
                        element.getColumn(),
                        "Array expression must have the same type.",
                        null)
                );
            }
        }

        return null;
    }

    // 🔍 Check variable reference expressions
    private Void visitVarRefExpr(JmmNode varRefExpr, SymbolTable table) {
        // Check if the return statement is inside a method
        SpecsCheck.checkNotNull(currentMethod, () -> "Expected current method to be set");

        String varName = varRefExpr.get("name");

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

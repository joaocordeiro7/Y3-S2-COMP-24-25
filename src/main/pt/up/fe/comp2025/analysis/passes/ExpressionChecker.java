package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;

import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.List;

public class ExpressionChecker extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.NEW_ARRAY, this::visitNewArrayExpr);
        addVisit(Kind.NEW_OBJECT, this::visitNewObjectExpr);
        addVisit(Kind.ARRAY_ACCESS, this::visitArrayAccessExpr);
        addVisit(Kind.METHOD_CALL, this::visitMethodCall);
        addVisit(Kind.LENGTH_EXPR, this::visitLengthExpr);
        addVisit(Kind.NOT_EXPR, this::visitNotExpr);
        addVisit(Kind.BINARY_OP, this::visitBinaryOp);
        addVisit(Kind.ARRAY_EXPR, this::visitArrayExpr);
    }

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
        } else {
            int sizeValue = Integer.parseInt(sizeExpr.get("intValue"));
            if (sizeValue < 0) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        newArrayExpr.getLine(),
                        newArrayExpr.getColumn(),
                        "Array size cannot be negative.",
                        null)
                );
            } else if (sizeValue == 0) {
                addReport(Report.newWarn(
                        Stage.SEMANTIC,
                        newArrayExpr.getLine(),
                        newArrayExpr.getColumn(),
                        "Creating an array of size 0 is not recommended.",
                        null)
                );
            }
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

    // 🔍 Check object creation expressions
    private Void visitNewObjectExpr(JmmNode newObjectExpr, SymbolTable table) {
        String className = newObjectExpr.get("className");

        // Check if object is of the file's class
        if (table.getClassName().equals(className)) return null;

        // Check if object is of the superclass
        if (table.getSuper() != null && table.getSuper().equals(className)) return null;

        // Check if class is imported
        for (String importName : table.getImports()) {
            String importClassName = importName.substring(importName.lastIndexOf('.') + 1);
            if (importClassName.equals(className)) return null;
        }

        // Object's class wasn't found
        addReport(Report.newError(
                Stage.SEMANTIC,
                newObjectExpr.getLine(),
                newObjectExpr.getColumn(),
                "Class '" + className + "' does not exist.",
                null)
        );

        JmmNode parentNode = newObjectExpr.getParent();

        // Check context of object creation
        if (!parentNode.getKind().equals("AssignExpr") && !parentNode.getKind().equals("AssignStmt")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    newObjectExpr.getLine(),
                    newObjectExpr.getColumn(),
                    "Object creation must be assigned to a variable.",
                    null)
            );
        }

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
        if (!(varType.getName().equals("int") && varType.isArray())) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    arrayAccessExpr.getLine(),
                    arrayAccessExpr.getColumn(),
                    "Variable '" + varRef.get("name") + "' is not an array.",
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
        } else if (indexExpr.hasAttribute("intValue")) { // :/
            int indexValue = Integer.parseInt(indexExpr.get("intValue"));
            if (indexValue < 0) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        arrayAccessExpr.getLine(),
                        arrayAccessExpr.getColumn(),
                        "Array index cannot be negative.",
                        null)
                );
            }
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
        } else if (!methodSignature.contains("...")) {
            List<JmmNode> params = methodCall.getChildren().subList(1, methodCall.getChildren().size());

            // Check if method call has the same number of parameters as the method signature
            int paramCount = TypeUtils.getSignatureParamCount(methodSignature);
            if (params.size() != paramCount) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        methodCall.getLine(),
                        methodCall.getColumn(),
                        "Method '" + methodName + "' expects " + paramCount +
                                " parameters, but got " + params.size(),
                        null)
                );
            }

            // Check each parameter type
            for (int i = 0; i < paramCount; i++) {
                Type expectedType = table.getParameters(methodSignature).get(i).getType();
                Type actualType = TU.getExprType(params.get(i));

                // Check if parameter types match
                if (!expectedType.getName().equals(actualType.getName())) {
                    addReport(Report.newError(
                            Stage.SEMANTIC,
                            methodCall.getLine(),
                            methodCall.getColumn(),
                            "Method '" + methodName + "' expects parameter of type '" +
                                    expectedType.getName() + "', but got '" + actualType.getName() + "'.",
                            null)
                    );
                }
            }
        }

        /* VarArgs Check Logic */

        var expectedParams = table.getParameters(methodSignature);

        if (expectedParams != null) {
            var actualArgs = methodCall.getChildren("Expr")
                    .stream()
                    .skip(1)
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

        // Check if the variable exists
        if (objectType.getName().equals("unknown")) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    lengthExpr.getLine(),
                    lengthExpr.getColumn(),
                    "Variable is not declared",
                    null)
            );
        }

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
                    "Operator '!' cannot be applied to non-boolean type '" + exprType.getName() + "'.",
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

        // Check if array expression is of type integer
        for (int i = 0; i < arrayStmt.getChildren().size(); i++) {
            JmmNode element = arrayStmt.getChild(i);

            if (!element.getKind().equals("IntegerLiteral")) {
                addReport(Report.newError(
                        Stage.SEMANTIC,
                        element.getLine(),
                        element.getColumn(),
                        "Array expression must contain only integer literals.",
                        null)
                );
                return null;
            }
        }

        return null;
    }
}

package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.List;

public class GeneralSemanticChecker extends AnalysisVisitor {

    private String currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::visitMethodDecl);
        addVisit(Kind.VAR_REF_EXPR, this::visitVarRefExpr);
        addVisit(Kind.RETURN_STMT, this::visitReturnStmt);
        addVisit("MethodCallExpr", this::visitMethodCallExpr);
        addVisit("BinaryOp", this::visitBinaryOp);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        currentMethod = method.get("name");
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

    // 🔍 Check return type validity
    private Void visitReturnStmt(JmmNode returnStmt, SymbolTable table) {
        if (currentMethod == null) return null;

        var expectedReturnType = table.getReturnType(currentMethod);
        var returnExpr = returnStmt.getChild(0);

        Type actualReturnType = getExprType(returnExpr, table);

        if (!expectedReturnType.equals(actualReturnType)) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    returnStmt.getLine(),
                    returnStmt.getColumn(),
                    "Return type mismatch: expected " + expectedReturnType.getName() + ", but got " + actualReturnType.getName(),
                    null)
            );
        }
        return null;
    }

    // 🔍 Check method calls
    private Void visitMethodCallExpr(JmmNode methodCall, SymbolTable table) {
        var methodName = methodCall.get("method");

        if (!table.getMethods().contains(methodName)) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Method '" + methodName + "' is not declared.",
                    null)
            );
            return null;
        }

        var expectedParams = table.getParameters(methodName);
        var actualArgs = methodCall.getChildren("Expr");

        if (expectedParams.size() != actualArgs.size()) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Method '" + methodName + "' expects " + expectedParams.size() + " parameters, but got " + actualArgs.size(),
                    null)
            );
        }
        return null;
    }

    // 🔍 Check binary operations
    private Void visitBinaryOp(JmmNode binaryOp, SymbolTable table) {
        JmmNode left = binaryOp.getChild(0);
        JmmNode right = binaryOp.getChild(1);

        Type leftType = getExprType(left, table);
        Type rightType = getExprType(right, table);

        String op = binaryOp.get("op");

        // Check if the operator is valid
        if (!(op.equals("*") || op.equals("+") || op.equals("-") || op.equals("/"))) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    binaryOp.getLine(),
                    binaryOp.getColumn(),
                    "Operator '" + op + "' is not valid for binary operations.",
                    null
            ));
        }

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

    // 🔍 Get type of expressions
    public Type getExprType(JmmNode expr, SymbolTable table) {
        switch (expr.getKind()) {
            case "IntegerLiteral":
                return new Type("int", false);
            case "BooleanLiteral":
                return new Type("boolean", false);
            case "VarRefExpr":
                return getVarType(expr, table);
            case "BinaryOp":
                return getBinaryOpType(expr, table);
            case "MethodCallExpr":
                return getMethodCallType(expr, table);
            default:
                throw new RuntimeException("Unexpected expression type: " + expr.getKind());
        }
    }

    // 🔍 Get variable type from symbol table
    private Type getVarType(JmmNode varRef, SymbolTable table) {
        String varName = varRef.get("name");

        for (Symbol local : table.getLocalVariables(currentMethod)) {
            if (local.getName().equals(varName)) return local.getType();
        }
        for (Symbol param : table.getParameters(currentMethod)) {
            if (param.getName().equals(varName)) return param.getType();
        }
        for (Symbol field : table.getFields()) {
            if (field.getName().equals(varName)) return field.getType();
        }

        addReport(Report.newError(
                Stage.SEMANTIC,
                varRef.getLine(),
                varRef.getColumn(),
                "Variable '" + varName + "' is not declared.",
                null));

        return new Type("unknown", false);
    }

    private Type getBinaryOpType(JmmNode binaryOp, SymbolTable table) {
        String operator = binaryOp.get("op");
        JmmNode leftExpr = binaryOp.getChild(0);
        JmmNode rightExpr = binaryOp.getChild(1);

        Type leftType = getExprType(leftExpr, table);
        Type rightType = getExprType(rightExpr, table);

        if (operator.equals("&&") || operator.equals("||")) {
            return new Type("boolean", false);
        }

        return new Type("int", false);
    }

    private Type getMethodCallType(JmmNode methodCall, SymbolTable table) {
        String methodName = methodCall.get("method");

        if (!table.getMethods().contains(methodName)) {
            addReport(Report.newError(
                    Stage.SEMANTIC,
                    methodCall.getLine(),
                    methodCall.getColumn(),
                    "Method '" + methodName + "' is not defined.",
                    null));
            return new Type("unknown", false);
        }

        return table.getReturnType(methodName);
    }
}
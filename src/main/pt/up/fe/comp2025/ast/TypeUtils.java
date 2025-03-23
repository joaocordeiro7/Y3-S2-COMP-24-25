package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;


/**
 * Utility methods regarding types.
 */
public class TypeUtils {

    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static Type convertType(JmmNode typeNode) {
        if (typeNode.getKind().equals("VarArgs"))
            return new Type("int", true);

        if (!typeNode.getKind().equals("TypeStmt"))
            throw new RuntimeException("convertType was called on a non-type node: " + typeNode.getKind());

        String typeName = typeNode.get("baseType");
        boolean isArray = typeNode.getChildren().stream().anyMatch(child -> child.getKind().equals("IsArray"));

        return new Type(typeName, isArray);
    }

    /**
     * Gets the {@link Type} of an arbitrary expression.
     */
    public Type getExprType(JmmNode expr) {
        return switch (Kind.fromString(expr.getKind())) {
            case EXPR, ARRAY_ACCESS, ASSIGN_EXPR -> getExprType(expr.getChild(0));
            case PAREN_EXPR -> getChildOrVoid(expr);
            case NEW_OBJECT -> new Type(expr.get("className"), false);
            case NEW_ARRAY, ARRAY_EXPR -> new Type("int", true);
            case VAR_REF -> getVariableType(expr);
            case BINARY_OP -> getBinaryOpType(expr);
            case METHOD_CALL -> getMethodReturnType(expr);
            case NOT_EXPR, BOOLEAN_LITERAL -> new Type("boolean", false);
            case LENGTH_EXPR, INTEGER_LITERAL -> new Type("int", false);
            case THIS_EXPR -> new Type(table.getClassName(), false);
            case VAR_ARGS -> new Type("int", true);
            default -> throw new RuntimeException("Unknown expression kind: " + Kind.fromString(expr.getKind()));
        };
    }

    // 🔍 Get binary operation type
    private Type getBinaryOpType(JmmNode binaryOp) {
        String op = binaryOp.get("op");

        if (op.equals("+") || op.equals("-") || op.equals("*") || op.equals("/"))
            return new Type("int", false);

        return new Type("boolean", false);
    }

    // 🔍 Get variable type
    public Type getVariableType(JmmNode varRef) {
        String varName = varRef.get("name");

        JmmNode methodNode = varRef.getAncestor("MethodDeclaration").orElse(null);
        if (methodNode != null) {
            String methodName = methodNode.get("name");

            for (Symbol param : table.getParameters(methodName)) {
                if (param.getName().equals(varName)) return param.getType();
            }

            for (Symbol local : table.getLocalVariables(methodName)) {
                if (local.getName().equals(varName)) return local.getType();
            }
        }

        for (Symbol field : table.getFields()) {
            if (field.getName().equals(varName)) return field.getType();
        }

        for (String method : table.getMethods()) {
            for (Symbol param : table.getParameters(method)) {
                if (param.getName().equals(varName)) return param.getType();
            }
        }

        return new Type("unknown", false);
    }


    // 🔍 Get method return type
    private Type getMethodReturnType(JmmNode methodCall) {
        String methodName = methodCall.get("method");

        for (String method : table.getMethods()) {
            if (method.equals(methodName)) return table.getReturnType(method);
        }

        var objectType = getExprType(methodCall.getChild(0));

        if (table.getImports().contains(objectType.getName())) return new Type("imported", false);

        return new Type("unknown", false);
    }

    // 🔍 Get child or void type
    private Type getChildOrVoid(JmmNode node) {
        if (node.getNumChildren() == 0) return new Type("void", false);
        return getExprType(node.getChild(0));
    }
}

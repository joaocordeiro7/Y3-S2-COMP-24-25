package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.*;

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
        boolean isArray = typeNode.get("isArray").equals("true");

        return new Type(typeName, isArray);
    }

    /**
     * Gets the {@link Type} of an arbitrary expression.
     */
    public Type getExprType(JmmNode expr) {
        return switch (Kind.fromString(expr.getKind())) {
            case TYPE_STMT -> convertType(expr);
            case EXPR, ASSIGN_EXPR -> getExprType(expr.getChild(0));
            case PAREN_EXPR -> getChildOrVoid(expr);
            case NEW_OBJECT -> new Type(expr.get("className"), false);
            case VAR_REF -> getVariableType(expr);
            case BINARY_OP -> getBinaryOpType(expr);
            case METHOD_CALL -> getMethodReturnType(expr);
            case THIS_EXPR -> new Type(table.getClassName(), false);
            case LENGTH_EXPR, INTEGER_LITERAL, ARRAY_ACCESS -> new Type("int", false);
            case NEW_ARRAY, ARRAY_EXPR, VAR_ARGS -> new Type("int", true);
            case NOT_EXPR, BOOLEAN_LITERAL -> new Type("boolean", false);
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
    private Type getVariableType(JmmNode varRef) {
        String varName = varRef.get("name");
        JmmNode methodNode = varRef.getAncestor("MethodDecl").orElse(null);

        if (methodNode != null) {
            String methodSignature = getMethodSignature(methodNode);

            for (Symbol param : table.getParameters(methodSignature)) {
                if (param.getName().equals(varName)) return param.getType();
            }

            for (Symbol local : table.getLocalVariables(methodSignature)) {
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

        // Check if variable is a library import
        for (String importName : table.getImports()) {
            String className = importName.substring(importName.lastIndexOf('.') + 1);
            if (className.equals(varName)) return new Type("imported", false);
        }

        return new Type("unknown", false);
    }

    // 🔍 Get method return type
    private Type getMethodReturnType(JmmNode methodCall) {
        String methodName = methodCall.get("method");
        JmmNode object = methodCall.getChild(0);
        int paramCount = methodCall.getNumChildren() - 1;

        // Check if variable is a library import
        if (object.getKind().equals("VarRef")) {
            for (String importName : table.getImports()) {
                String className = importName.substring(importName.lastIndexOf('.') + 1);
                if (className.equals(object.get("name")))
                    return new Type("imported", false);
            }
        }

        // Check if method is declared in the class
        for (String method : table.getMethods()) {
            if (getSignatureName(method).equals(methodName))
                if (method.contains("...")) {
                    if (paramCount >= getSignatureParamCount(method))
                        return table.getReturnType(method);
                } else {
                    if (paramCount == getSignatureParamCount(method))
                        return table.getReturnType(method);
                }
        }

        var objectType = getExprType(methodCall.getChild(0));

        if (table.getImports().contains(objectType.getName())) return new Type("imported", false);
        if (table.getClassName().equals(objectType.getName()) && (!(table.getSuper() == null))) return new Type("imported", false);

        return new Type("unknown", false);
    }

    // 🔍 Get child or void type
    private Type getChildOrVoid(JmmNode node) {
        if (node.getNumChildren() == 0) return new Type("void", false);
        return getExprType(node.getChild(0));
    }

    // 🔍 Check if variable is a reserved keyword
    public static boolean isReservedKeyword(String varName) {
        return switch (varName) {
            case "class", "else", "extends", "if", "import", "int", "new", "public", "private", "return", "static", "this", "true", "void", "while" -> true;
            default -> false;
        };
    }

    // 🔍 Build a method's signature from its AST node
    public static String getMethodSignature(JmmNode methodNode) {
        String methodName = methodNode.get("name");

        StringBuilder signatureBuilder = new StringBuilder(methodName).append("(");

        boolean firstParam = true;
        for (JmmNode paramNode : methodNode.getChildren("ParamDecl")) {
            if (!firstParam) signatureBuilder.append(",");

            JmmNode typeNode = paramNode.getChild(0);

            if (typeNode.getKind().equals("VarArgs")) {
                signatureBuilder.append("int...");
                continue;
            }

            String paramType = typeNode.get("baseType");
            boolean isArray = typeNode.get("isArray").equals("true");
            if (isArray) paramType += "[]";

            signatureBuilder.append(paramType);

            firstParam = false;
        }

        signatureBuilder.append(")");

        return signatureBuilder.toString();
    }

    // 🔍 Get method name from signature
    public static String getSignatureName(String signature) {
        return signature.substring(0, signature.indexOf("("));
    }

    // 🔍 Get method parameters count from signature
    public static int getSignatureParamCount(String signature) {
        return signature.substring(signature.indexOf("(") + 1, signature.indexOf(")")).split(",").length;
    }

    // 🔍 Find method signature from method call
    public String findMethodSignature(JmmNode methodCall) {
        String methodName = methodCall.get("method");
        int paramCount = methodCall.getNumChildren() - 1;

        for (String method : table.getMethods()) {
            if (getSignatureName(method).equals(methodName))
                if (method.contains("...")) {
                    if (paramCount >= getSignatureParamCount(method))
                        return method;
                } else {
                    if (paramCount == getSignatureParamCount(method))
                        return method;
                }
        }

        return null;
    }

    // 🔍 Middle Man to help with the traversal
    public static List<JmmNode> collectBlockVarDecls(JmmNode root) {
        List<JmmNode> collectedNodes = new ArrayList<>();
        traverseAndCollectBlockVarDecls(root, collectedNodes);
        return collectedNodes;
    }

    // 🔍 Traverse the AST and collect all BlockVarDecl nodes
    private static void traverseAndCollectBlockVarDecls(JmmNode currentNode, List<JmmNode> collectedNodes) {
        if (currentNode == null) return;

        if (currentNode.getKind().equals("BlockVarDecl"))
            collectedNodes.add(currentNode.getChild(0));

        for (JmmNode child : currentNode.getChildren())
            traverseAndCollectBlockVarDecls(child, collectedNodes);
    }

    // 🔍 Check if a method is static
    public static boolean isMethodStatic(JmmNode node) {
        do {
            if (node.getKind().equals("MethodDeclaration") ||
                node.getKind().equals("VoidMethod") ||
                node.getKind().equals("MainMethod")) break;
            node = node.getParent();
        } while (node != null);

        assert node != null;

        return node.get("isStatic").equals("true");
    }
}

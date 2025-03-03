package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

/**
 * Utility methods regarding types.
 */
public class TypeUtils {


    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static Type newIntType() {
        return new Type("int", false);
    }

    public static Type convertType(JmmNode typeNode) {
        if (!typeNode.getKind().equals("TypeStmt") && !typeNode.getKind().equals("VarArgs")) {
            throw new RuntimeException("Unexpected type node: " + typeNode.getKind());
        }

        // Extract the base type (primitive type or object name)
        String typeName = typeNode.get("baseType");

        //check if its array by checking isArray
        boolean isArray = typeNode.getChildren().stream()
                .anyMatch(child -> child.getKind().equals("IsArray"));

        return new Type(typeName, isArray);
    }



    /**
     * Gets the {@link Type} of an arbitrary expression.
     *
     * @param expr
     * @return
     */
    public Type getExprType(JmmNode expr) {

        // TODO: Update when there are new types
        return new Type("int", false);
    }


}

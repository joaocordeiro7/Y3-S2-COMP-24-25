package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.specs.util.SpecsStrings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Enum that mirrors the nodes that are supported by the AST.
 * This enum allows to handle nodes in a safer and more flexible way that using strings with the names of the nodes.
 */
public enum Kind {
    // Root
    PROGRAM,
    // Import Declaration
    IMPORT_DECL,
    // Class Declaration
    CLASS_DECL,
    // Return Statement
    RETURN_STMT,
    // Parameter Declaration
    PARAM_DECL,
    // Variable Declaration
    VAR_DECL,
    ASSIGN_STMT,
    VAR_DECL_STMT,
    // Types
    TYPE,
    TYPE_STMT,
    VAR_ARGS,
    // Method Declaration
    METHOD_DECL,
    MAIN_METHOD,
    VOID_METHOD,
    METHOD_DECLARATION,
    // Statements
    STMT,
    BLOCK_STMT,
    IF_STMT,
    WHILE_STMT,
    ARRAY_ASSIGN,
    BLOCK_VAR_DECL,
    BLOCK_RETURN,
    EXPR_STMT,
    // Expressions
    EXPR,
    PAREN_EXPR,
    NEW_ARRAY,
    NEW_OBJECT,
    ARRAY_ACCESS,
    METHOD_CALL,
    LENGTH_EXPR,
    THIS_EXPR,
    NOT_EXPR,
    BINARY_OP,
    ASSIGN_EXPR,
    ARRAY_EXPR,
    INTEGER_LITERAL,
    BOOLEAN_LITERAL,
    VAR_REF;

    private final String name;

    Kind() {
        this.name = SpecsStrings.toCamelCase(name(), "_", true);
    }

    public String getNodeName() {
        return name;
    }

    @Override
    public String toString() {
        return getNodeName();
    }

    public static Kind fromString(String kind) {
        for (Kind k : Kind.values()) {
            if (k.getNodeName().equals(kind)) {
                return k;
            }
        }
        throw new RuntimeException("Could not convert string '" + kind + "' to a Kind");
    }

    /* Unused Methods */

    /**
     * Returns a list with the node names of the given kinds.
     */
    public static List<String> toNodeName(Kind firstKind, Kind... otherKinds) {
        var nodeNames = new ArrayList<String>();
        nodeNames.add(firstKind.getNodeName());

        for(Kind kind : otherKinds) {
            nodeNames.add(kind.getNodeName());
        }

        return nodeNames;
    }

    /**
     * Tests if the given JmmNode has the same kind as this type.
     */
    public boolean check(JmmNode node) {
        return node.isInstance(this);
    }

    /**
     * Performs a check and throws if the test fails. Otherwise, does nothing.
     */
    public void checkOrThrow(JmmNode node) {
        if (!check(node))
            throw new RuntimeException("Node '" + node + "' is not a '" + getNodeName() + "'");
    }

    /**
     * Performs a check on all kinds to test and returns false if none matches. Otherwise, returns true.
     */
    public static boolean check(JmmNode node, Kind... kindsToTest) {
        for (Kind k : kindsToTest)
            if (k.check(node))
                return true;
        return false;
    }

    /**
     * Performs a check an all kinds to test and throws if none matches. Otherwise, does nothing.
     */
    public static void checkOrThrow(JmmNode node, Kind... kindsToTest) {
        if (!check(node, kindsToTest))
            throw new RuntimeException("Node '" + node + "' is not any of " + Arrays.asList(kindsToTest));
    }
}

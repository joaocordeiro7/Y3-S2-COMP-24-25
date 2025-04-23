package pt.up.fe.comp2025.optimization;


import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import static pt.up.fe.comp2025.ast.Kind.*;

import java.util.*;

public class AstOptimizationVisitor extends AJmmVisitor<Void, Void> {

    static class ConstValue {
        String value;
        String type;

        ConstValue(String value, String type) {
            this.value = value;
            this.type = type;
        }
    }

    private final SymbolTable table;
    private final TypeUtils types;

    Map<String, ConstValue> constants = new HashMap<>();

    public AstOptimizationVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        buildVisitor();
    }

    @Override
    protected void buildVisitor() {
        addVisit(BINARY_OP, this::foldBinaryOp);
        addVisit(ASSIGN_EXPR, this::visitAssignExpr);
        addVisit(VAR_REF, this::visitVarRef);
        addVisit(WHILE_STMT, this::visitWhileStmt);
        addVisit(EXPR_STMT, this::defaultVisit);
        addVisit(RETURN_STMT, this::defaultVisit);
        addVisit(IF_STMT, this::defaultVisit);
        addVisit(IMPORT_DECL, this::defaultVisit);
        addVisit(CLASS_DECL, this::defaultVisit);
        addVisit(MAIN_METHOD, this::defaultVisit);
        addVisit(METHOD_DECL, this::defaultVisit);
        addVisit(PROGRAM, this::defaultVisit);
        setDefaultVisit(this::defaultVisit);
    }

    private Void visitWhileStmt(JmmNode node, Void unused) {
        var condition = node.getChild(0);
        var body = node.getChild(1);

        for (var stmt : body.getDescendants("AssignExpr")) {
            var target = stmt.getChild(0);
            if (target.getKind().equals("VarRef")) {
                String name = target.get("name");
                constants.remove(name); // invalidate
            }
        }

        visit(condition);
        visit(body);

        return null;
    }


    private Void visitVarRef(JmmNode node, Void unused) {
        String varName = node.get("name");

        if (!constants.containsKey(varName))
            return null;

        ConstValue constVal = constants.get(varName);
        JmmNodeImpl replacement;

        if (constVal.type.equals("int")) {
            replacement = makeIntLiteral(Integer.parseInt(constVal.value));
        } else if (constVal.type.equals("bool")) {
            replacement = makeBoolLiteral(Boolean.parseBoolean(constVal.value));
        } else {
            throw new RuntimeException("Unknown constant type: " + constVal.type);
        }

        node.getParent().setChild(replacement, node.getIndexOfSelf());

        return null;
    }


    private Void visitAssignExpr(JmmNode node, Void unused) {
        var target = node.getChild(0);
        var value = node.getChild(1);

        if (value.getKind().equals("IntegerLiteral")) {
            constants.put(target.get("name"), new ConstValue(value.get("intValue"), "int"));
        } else if (value.getKind().equals("BooleanLiteral")) {
            constants.put(target.get("name"), new ConstValue(value.get("boolValue"), "bool"));
        }

        visit(value);
        return null;
    }


    private Void foldBinaryOp(JmmNode node, Void unused) {
        var left = node.getChild(0);
        var right = node.getChild(1);
        String op = node.get("op");

        visit(left);
        visit(right);

        left = node.getChild(0);
        right = node.getChild(1);

        boolean isIntOp = left.getKind().equals("IntegerLiteral") && right.getKind().equals("IntegerLiteral");
        boolean isBoolOp = left.getKind().equals("BooleanLiteral") && right.getKind().equals("BooleanLiteral");

        if (!isIntOp && !isBoolOp) return null;

        JmmNodeImpl foldedNode;

        if (isIntOp) {
            int leftVal = Integer.parseInt(left.get("intValue"));
            int rightVal = Integer.parseInt(right.get("intValue"));

            if (op.equals("/") && rightVal == 0) {
                throw new RuntimeException("Division by zero in binary operation");
            }

            foldedNode = switch (op) {
                case "+" -> makeIntLiteral(leftVal + rightVal);
                case "-" -> makeIntLiteral(leftVal - rightVal);
                case "*" -> makeIntLiteral(leftVal * rightVal);
                case "/" -> makeIntLiteral(leftVal / rightVal);
                case "<" -> makeBoolLiteral(leftVal < rightVal);
                case ">" -> makeBoolLiteral(leftVal > rightVal);
                case "<=" -> makeBoolLiteral(leftVal <= rightVal);
                case ">=" -> makeBoolLiteral(leftVal >= rightVal);
                case "==" -> makeBoolLiteral(leftVal == rightVal);
                case "!=" -> makeBoolLiteral(leftVal != rightVal);
                default -> throw new RuntimeException("Unsupported op for integers: " + op);
            };

        } else { // isBoolOp
            boolean leftVal = Boolean.parseBoolean(left.get("boolValue"));
            boolean rightVal = Boolean.parseBoolean(right.get("boolValue"));

            foldedNode = switch (op) {
                case "&&" -> makeBoolLiteral(leftVal && rightVal);
                case "||" -> makeBoolLiteral(leftVal || rightVal);
                case "==" -> makeBoolLiteral(leftVal == rightVal);
                case "!=" -> makeBoolLiteral(leftVal != rightVal);
                default -> throw new RuntimeException("Unsupported op for booleans: " + op);
            };
        }

        node.getParent().setChild(foldedNode, node.getIndexOfSelf());

        return null;
    }

    private Void defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) {
            visit(child);
        }
        return null;
    }

    private JmmNodeImpl makeIntLiteral(int value) {
        var node = new JmmNodeImpl(List.of("IntegerLiteral"));
        node.put("intValue", Integer.toString(value));
        return node;
    }

    private JmmNodeImpl makeBoolLiteral(boolean value) {
        var node = new JmmNodeImpl(List.of("BooleanLiteral"));
        node.put("boolValue", Boolean.toString(value));
        return node;
    }
}

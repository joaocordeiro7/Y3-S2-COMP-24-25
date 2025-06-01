package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;

import pt.up.fe.comp2025.ast.TypeUtils;
import static pt.up.fe.comp2025.ast.Kind.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates OLLIR code from JmmNodes that are expressions.
 */
public class OllirExprGeneratorVisitor extends PreorderJmmVisitor<Void, OllirExprResult> {

    private final TypeUtils types;
    private final SymbolTable table;
    private final OptUtils ollirTypes;
    private String currentMethodSignature;

    public OllirExprGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils();
    }

    @Override
    protected void buildVisitor() {
        addVisit(VAR_REF, this::visitVarRef);
        addVisit(BINARY_OP, this::visitBinExpr);
        addVisit(INTEGER_LITERAL, this::visitInteger);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(NEW_ARRAY, this::visitNewArray);
        addVisit(LENGTH_EXPR, this::visitLengthExpr);
        addVisit(ARRAY_ACCESS, this::visitArrayAccess);
        addVisit(NEW_OBJECT, this::visitNewObject);
        addVisit(BOOLEAN_LITERAL, this::visitBooleanLiteral);

        setDefaultVisit(this::defaultVisit);
    }

    public void setCurrentMethodSignature(String sig) {
        this.currentMethodSignature = sig;
    }

    private OllirExprResult visitBooleanLiteral(JmmNode node, Void unused) {
        String val = node.get("boolValue").equals("true") ? "1.bool" : "0.bool";
        return new OllirExprResult(val);
    }

    private OllirExprResult visitNewObject(JmmNode node, Void unused) {
        String className = node.get("className");

        String tempVar = ollirTypes.nextTemp();
        String type = "." + className;

        StringBuilder code = new StringBuilder();
        code.append(tempVar).append(type)
                .append(" :=.").append(className)
                .append(" new(").append(className).append(")").append(type).append(";\n");

        code.append("invokespecial(").append(tempVar).append(type).append(", \"<init>\").V;\n");

        return new OllirExprResult(tempVar + type, code);
    }

    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        var array = visit(node.getChild(0));
        var index = visit(node.getChild(1));

        String tempIndex = ollirTypes.nextTemp();
        String tempResult = ollirTypes.nextTemp();
        String type = ".i32";

        StringBuilder computation = new StringBuilder();

        computation.append(array.getComputation());
        computation.append(index.getComputation());

        computation.append(tempIndex).append(type).append(" :=.i32 ").append(index.getCode()).append(";\n");

        computation.append(tempResult).append(type).append(" :=.i32 ").append(array.getCode())
                .append("[").append(tempIndex).append(type).append("]").append(type).append(";\n");

        return new OllirExprResult(tempResult + type, computation);
    }

    private OllirExprResult visitLengthExpr(JmmNode node, Void unused) {
        var arrayRef = visit(node.getChild(0));
        String temp = ollirTypes.nextTemp();
        StringBuilder computation = new StringBuilder();

        computation.append(arrayRef.getComputation());
        computation.append(temp).append(".i32 :=.i32 arraylength(")
                .append(arrayRef.getCode()).append(").i32;\n");

        return new OllirExprResult(temp + ".i32", computation);
    }

    private OllirExprResult visitNewArray(JmmNode node, Void unused) {
        var expr = visit(node.getChild(0));
        String temp = ollirTypes.nextTemp();
        String arrayType = ".array.i32";

        StringBuilder computation = new StringBuilder();
        computation.append(expr.getComputation());
        computation.append(temp).append(arrayType)
                .append(" :=.array.i32 new(array, ")
                .append(expr.getCode())
                .append(").array.i32;\n");

        return new OllirExprResult(temp + arrayType, computation);
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        var methodName = node.get("method");
        var caller = node.getChild(0);
        var args = node.getChildren().subList(1, node.getNumChildren());

        StringBuilder computation = new StringBuilder();
        StringBuilder argsCode = new StringBuilder();

        List<OllirExprResult> argResults = new ArrayList<>();
        for (var arg : args) {
            var argResult = visit(arg);
            computation.append(argResult.getComputation());
            argResults.add(argResult);
        }

        String callerName;
        String callerOllirType;

        if (caller.getKind().equals("ThisExpr")) {
            callerName = "this";
            callerOllirType = ollirTypes.toOllirType(types.getExprType(caller));
        } else if (caller.getKind().equals("MethodCall")) {
            callerName = "method";
            callerOllirType = ollirTypes.toOllirType(types.getExprType(caller));
        } else {
            callerName = caller.get("name");
            callerOllirType = ollirTypes.toOllirType(types.getExprType(caller));
        }

        String signature = types.findMethodSignature(node);
        boolean isVarargs = signature != null && signature.contains("...");

        String call;

        if (table.getImports().contains(callerName)) {
            for (int i = 0; i < argResults.size(); i++) {
                argsCode.append(argResults.get(i).getCode());
                if (i < argResults.size() - 1) argsCode.append(", ");
            }
            call = "invokestatic(" + callerName + ", \"" + methodName + "\", " + argsCode + ").V";
        } else {
            if (isVarargs) {
                String arrayTemp = ollirTypes.nextTemp();
                String arrayType = ".array.i32"; // Update if needed

                computation.append(arrayTemp)
                        .append(arrayType)
                        .append(" :=.array.i32 new(array, ")
                        .append(argResults.size())
                        .append(".i32).array.i32;\n");

                for (int i = 0; i < argResults.size(); i++) {
                    computation.append(argResults.get(i).getComputation());
                    computation.append(arrayTemp)
                            .append("[")
                            .append(i)
                            .append(".i32]")
                            .append(".i32 :=.i32 ")
                            .append(argResults.get(i).getCode())
                            .append(";\n");
                }

                String resultTemp = ollirTypes.nextTemp();
                call = resultTemp + ".i32 :=.i32 invokevirtual(" + callerName + callerOllirType + ", \"" + methodName + "\", " + arrayTemp + arrayType + ").i32;\n";
                computation.append(call);
                return new OllirExprResult(resultTemp + ".i32", computation);

            } else {
                for (int i = 0; i < argResults.size(); i++) {
                    argsCode.append(argResults.get(i).getCode());
                    if (i < argResults.size() - 1) argsCode.append(", ");
                }
                if (argResults.size() > 0) {
                    call = "invokevirtual(" + callerName + callerOllirType + ", \"" + methodName + "\", " + argsCode + ").i32";
                } else {
                    call = "invokevirtual(" + callerName + callerOllirType + ", \"" + methodName + "\").i32";
                }
            }
        }

        return new OllirExprResult(call, computation);
    }

    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        var intType = new Type("int", false);
        String ollirIntType = ollirTypes.toOllirType(intType);
        String code = node.get("intValue") + ollirIntType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        String op = node.get("op");

        if (!op.equals("&&") && !op.equals("||")) {
            // normal binary op (like +, -, <, etc)
            var lhs = visit(node.getChild(0));
            var rhs = visit(node.getChild(1));

            StringBuilder comp = new StringBuilder();
            comp.append(lhs.getComputation());
            comp.append(rhs.getComputation());

            Type type = types.getExprType(node);
            String ollirType = ollirTypes.toOllirType(type);
            String temp = ollirTypes.nextTemp();

            comp.append(temp).append(ollirType).append(" := ").append(ollirType).append(" ")
                    .append(lhs.getCode()).append(" ").append(op).append(ollirType).append(" ")
                    .append(rhs.getCode()).append(";\n");

            return new OllirExprResult(temp + ollirType, comp);
        }

        // short-circuit handling for && and ||
        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));
        String resTemp = ollirTypes.nextTemp("bool");
        String endLabel = ollirTypes.nextTemp("end");

        StringBuilder comp = new StringBuilder();

        // Evaluate lhs
        comp.append(lhs.getComputation());
        comp.append(resTemp).append(".bool :=.bool ").append(lhs.getCode()).append(";\n");

        if (op.equals("&&")) {
            comp.append("if (!.bool ").append(resTemp).append(".bool) goto ").append(endLabel).append(";\n");
        } else { // op == "||"
            comp.append("if (.bool ").append(resTemp).append(".bool) goto ").append(endLabel).append(";\n");
        }

        // Evaluate rhs
        comp.append(rhs.getComputation());
        comp.append(resTemp).append(".bool :=.bool ").append(rhs.getCode()).append(";\n");

        // End
        comp.append(endLabel).append(":\n");

        return new OllirExprResult(resTemp + ".bool", comp);
    }

    private OllirExprResult visitVarRef(JmmNode node, Void unused) {
        var id = node.get("name");
        Type type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);

        // locals/params first
        var locals = table.getLocalVariables(currentMethodSignature);
        if (locals == null) locals = List.of();
        var params = table.getParameters(currentMethodSignature);
        if (params == null) params = List.of();

        boolean isLocal = locals.stream().anyMatch(v -> v.getName().equals(id));
        boolean isParam = params.stream().anyMatch(v -> v.getName().equals(id));

        // assignment LHS
        boolean isAssignmentLHS = node.getParent() != null
                && node.getParent().getKind().equals(ASSIGN_EXPR)
                && node.getParent().getChild(0) == node;

        // param or local
        if (isLocal || isParam) {
            return new OllirExprResult(id + ollirType);
        }

        // otherwise, check if is field
        boolean isField = table.getFields().stream().anyMatch(f -> f.getName().equals(id));
        if (isField) {
            if (isAssignmentLHS) {
                // field write
                return new OllirExprResult("putfield(this, " + id + ollirType + ", ");
            } else {
                // field read
                String temp = ollirTypes.nextTemp();
                StringBuilder comp = new StringBuilder();
                comp.append(temp).append(ollirType)
                        .append(" :=").append(ollirType).append(" getfield(this, ")
                        .append(id).append(ollirType).append(")").append(ollirType).append(";\n");
                return new OllirExprResult(temp + ollirType, comp);
            }
        }

        return new OllirExprResult(id + ollirType);
    }

    /**
     * Default visitor. Visits every child node and return an empty result.
     *
     */
    private OllirExprResult defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) visit(child);
        return OllirExprResult.EMPTY;
    }
}

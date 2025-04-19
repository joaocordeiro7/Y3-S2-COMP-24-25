package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import static pt.up.fe.comp2025.ast.Kind.*;

/**
 * Generates OLLIR code from JmmNodes that are expressions.
 */
public class OllirExprGeneratorVisitor extends PreorderJmmVisitor<Void, OllirExprResult> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";

    private final SymbolTable table;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    public OllirExprGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
    }


    @Override
    protected void buildVisitor() {
        addVisit(VAR_REF, this::visitVarRef);
        addVisit(BINARY_OP, this::visitBinExpr);
        addVisit(INTEGER_LITERAL, this::visitInteger);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(NEW_ARRAY, this::visitNewArray);

        setDefaultVisit(this::defaultVisit);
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
        var args = node.getChildren("Expr");
        var argsCode = new StringBuilder();

        for (int i = 0; i < args.size(); i++) {
            var argResult = visit(args.get(i));
            argsCode.append(argResult.getCode());
            if (i < args.size() - 1) argsCode.append(", ");
        }

        String className = "this";
        if (node.getChild(0).getKind().equals("VarRef")) {
            className = node.getChild(0).get("name");
        }

        String callCode = "invokestatic(" + className + ", \"" + methodName + "\", " + argsCode + ").V";

        return new OllirExprResult(callCode);
    }

    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        var intType = new Type("int", false);
        String ollirIntType = ollirTypes.toOllirType(intType);
        String code = node.get("intValue") + ollirIntType;
        return new OllirExprResult(code);
    }


    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {

        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        // code to compute the children
        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        // code to compute self
        Type resType = types.getExprType(node);
        String resOllirType = ollirTypes.toOllirType(resType);
        String code = ollirTypes.nextTemp() + resOllirType;

        computation.append(code).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append(lhs.getCode()).append(SPACE);

        Type type = types.getExprType(node);
        computation.append(node.get("op")).append(ollirTypes.toOllirType(type)).append(SPACE)
                .append(rhs.getCode()).append(END_STMT);

        return new OllirExprResult(code, computation);
    }


    private OllirExprResult visitVarRef(JmmNode node, Void unused) {

        var id = node.get("name");
        Type type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);

        String code = id + ollirType;

        return new OllirExprResult(code);
    }

    /**
     * Default visitor. Visits every child node and return an empty result.
     *
     * @param node
     * @param unused
     * @return
     */
    private OllirExprResult defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return OllirExprResult.EMPTY;
    }

}

package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;

import pt.up.fe.comp2025.ast.TypeUtils;
import static pt.up.fe.comp2025.ast.Kind.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Generates OLLIR code from JmmNodes that are not expressions.
 */
public class OllirGeneratorVisitor extends AJmmVisitor<Void, String> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";
    private final String NL = "\n";
    private final String L_BRACKET = " {\n";
    private final String R_BRACKET = "}\n";


    private final SymbolTable table;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    private final OllirExprGeneratorVisitor exprVisitor;

    private JmmNode currentMethodNode;
    private int ifCounter = 0;
    private int whileCounter = 0;

    public OllirGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
        exprVisitor = new OllirExprGeneratorVisitor(table);
    }


    @Override
    protected void buildVisitor() {

        addVisit(PROGRAM, this::visitProgram);
        addVisit(CLASS_DECL, this::visitClass);
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(PARAM_DECL, this::visitParam);
        addVisit(RETURN_STMT, this::visitReturn);
        addVisit(ASSIGN_EXPR, this::visitAssignStmt);
        addVisit(MAIN_METHOD, this::visitMainMethod);
        addVisit(EXPR_STMT, this::visitExprStmt);
        addVisit(IF_STMT, this::visitIfStmt);
        addVisit(WHILE_STMT, this::visitWhileStmt);
        addVisit(ARRAY_ASSIGN, this::visitArrayAssign);

        setDefaultVisit(this::defaultVisit);
    }

    private String visitArrayAssign(JmmNode node, Void unused) {
        var arrayName = node.get("array");
        var index = exprVisitor.visit(node.getChild(0));
        var value = exprVisitor.visit(node.getChild(1));

        StringBuilder code = new StringBuilder();
        code.append(index.getComputation());
        code.append(value.getComputation());

        code.append(arrayName).append("[").append(index.getCode()).append("].i32 :=.i32 ").append(value.getCode()).append(";\n");

        return code.toString();
    }


    private String visitWhileStmt(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        var condition = exprVisitor.visit(node.getChild(0));
        var body = node.getChild(1);

        String whileLabel = "while" + whileCounter;
        String endLabel = "endif" + whileCounter;
        whileCounter++;

        // while start
        code.append(whileLabel).append(":\n");

        // condition evaluation
        code.append(condition.getComputation());

        String tmpVar = ollirTypes.nextTemp("tmp");
        String boolType = ".bool";
        code.append(tmpVar).append(boolType).append(" :=.bool ").append(condition.getCode()).append(";\n");

        // jump if condition fails
        code.append("if (!.bool ").append(tmpVar).append(boolType).append(") goto ").append(endLabel).append(";\n");

        // body
        code.append(visit(body));

        // loop again
        code.append("goto ").append(whileLabel).append(";\n");

        // loop end
        code.append(endLabel).append(":\n");

        return code.toString();
    }


    private String visitIfStmt(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        var conditionNode = node.getChild(0);
        var thenStmt = node.getChild(1);
        var elseStmt = node.getChild(2);

        var cond = exprVisitor.visit(conditionNode);

        String thenLabel = "then" + ifCounter;
        String endLabel = "endif" + ifCounter;
        ifCounter++;

        String tmpVar = ollirTypes.nextTemp("tmp");
        String boolType = ".bool";

        // evaluate condition
        code.append(cond.getComputation());
        code.append(tmpVar).append(boolType).append(" :=.bool ").append(cond.getCode()).append(";\n");

        // if check
        code.append("if (").append(tmpVar).append(boolType).append(") goto ").append(thenLabel).append(";\n");

        // else body
        if (elseStmt.getNumChildren() == 1 && elseStmt.getChild(0).getKind().equals("IfStmt")) {
            code.append(visitIfStmt(elseStmt.getChild(0), unused));
        } else {
            code.append(visit(elseStmt));
        }

        // goto endif
        code.append("goto ").append(endLabel).append(";\n");

        // then body
        code.append(thenLabel).append(":\n");
        code.append(visit(thenStmt));

        // 6. end label
        code.append(endLabel).append(":\n");

        return code.toString();
    }

    private String visitExprStmt(JmmNode node, Void unused) {
        JmmNode expr = node.getChild(0);

        return switch (expr.getKind()) {
            case "AssignExpr" -> visitAssignStmt(expr, null);
            default -> {
                var exprResult = exprVisitor.visit(expr);
                yield exprResult.getComputation() + exprResult.getCode() + ";\n";
            }
        };
    }


    private String visitMainMethod(JmmNode node, Void unused) {
        this.currentMethodNode = node;

        var methodSignature = TypeUtils.getMethodSignature(node);
        exprVisitor.setCurrentMethodSignature(methodSignature);

        StringBuilder code = new StringBuilder(".method public static main(args.array.String).V");
        code.append(L_BRACKET);

        // rest of its children stmts
        for (var child : node.getChildren()) {
            if (!child.getKind().equals("ParamDecl") &&
                    !child.getKind().equals("TypeStmt") &&
                    !child.getKind().equals("VarDeclStmt")) {

                code.append("   ").append(visit(child));
            }
        }

        if (!code.toString().contains("ret.V")) {
            code.append("   ret.V;\n");
        }

        // build body
        code.append(R_BRACKET);
        return code.toString();
    }

    private String visitAssignStmt(JmmNode node, Void unused) {
        var rhs = exprVisitor.visit(node.getChild(1));
        var left = node.getChild(0);

        Type thisType = types.getExprType(left);
        String typeString = ollirTypes.toOllirType(thisType);
        var varName = left.get("name");

        StringBuilder code = new StringBuilder();
        code.append(rhs.getComputation());

        // check if field
        String methodSignature = TypeUtils.getMethodSignature(currentMethodNode);
        boolean isField = table.getFields().stream().anyMatch(f -> f.getName().equals(varName));
        var locals = table.getLocalVariables(methodSignature);
        if (locals == null) locals = List.of();
        var params = table.getParameters(methodSignature);
        if (params == null) params = List.of();
        boolean isLocal = locals.stream().anyMatch(v -> v.getName().equals(varName));
        boolean isParam = params.stream().anyMatch(v -> v.getName().equals(varName));

        if (isField && !isLocal && !isParam) {
            // putfield for field assignment
            code.append("putfield(this, ")
                    .append(varName).append(typeString).append(", ")
                    .append(rhs.getCode()).append(").V;\n");
        } else {
            // local/param assignment
            code.append(varName).append(typeString).append(" ")
                    .append(ASSIGN).append(typeString).append(" ")
                    .append(rhs.getCode()).append(END_STMT);
        }

        return code.toString();
    }



    private String visitReturn(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        var expr = node.getNumChildren() > 0 ? exprVisitor.visit(node.getChild(0)) : OllirExprResult.EMPTY;

        String methodSignature = TypeUtils.getMethodSignature(currentMethodNode);
        Type retType = table.getReturnType(methodSignature);

        code.append(expr.getComputation());
        code.append("ret");
        code.append(ollirTypes.toOllirType(retType));
        code.append(SPACE);

        code.append(expr.getCode());

        code.append(END_STMT);

        return code.toString();
    }


    private String visitParam(JmmNode node, Void unused) {

        var typeCode = ollirTypes.toOllirType(node.getChild(0));
        var id = node.get("name");

        String code = id + typeCode;

        return code;
    }


    private String visitMethodDecl(JmmNode node, Void unused) {
        this.currentMethodNode = node;

        var methodSignature = TypeUtils.getMethodSignature(node);
        exprVisitor.setCurrentMethodSignature(methodSignature);

        StringBuilder code = new StringBuilder(".method ");

        boolean isPublic = node.getBoolean("isPublic", false);

        if (isPublic) {
            code.append("public ");
        }

        // name
        var name = node.get("name");
        code.append(name);

        // params
        var paramNodes = node.getChildren(PARAM_DECL);
        var paramsCode = paramNodes.stream()
                .map(this::visit)
                .collect(Collectors.joining(", "));

        code.append("(").append(paramsCode).append(")");

        // type
        var returnType = table.getReturnType(methodSignature);
        var retType = ollirTypes.toOllirType(returnType);
        code.append(retType);
        code.append(L_BRACKET);

        // rest of its children stmts
        for (var child : node.getChildren()) {
            if (!child.getKind().equals("ParamDecl") &&
                    !child.getKind().equals("TypeStmt") &&
                    !child.getKind().equals("VarDeclStmt")) {

                code.append("   ").append(visit(child));
            }
        }

        code.append(R_BRACKET);
        code.append(NL);

        return code.toString();
    }


    private String visitClass(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        code.append(NL);
        code.append(table.getClassName());

        if (table.getSuper() != null && !table.getSuper().isEmpty()) {
            code.append(" extends ").append(table.getSuper());
        }
        
        code.append(L_BRACKET);
        code.append(NL);

        for (var field : table.getFields()) {
            String fieldName = field.getName();
            String fieldType = ollirTypes.toOllirType(field.getType());
            code.append(".field public ").append(fieldName).append(fieldType).append(";\n");
        }

        code.append(NL);

        code.append(buildConstructor());
        code.append(NL);

        for (var child : node.getChildren(METHOD_DECL)) {
            var result = visit(child);
            code.append(result);
        }

        code.append(R_BRACKET);

        return code.toString();
    }

    private String buildConstructor() {

        return """
                .construct %s().V {
                    invokespecial(this, "<init>").V;
                }
                """.formatted(table.getClassName());
    }


    private String visitProgram(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        node.getChildren().stream()
                .map(this::visit)
                .forEach(code::append);

        return code.toString();
    }

    /**
     * Default visitor. Visits every child node and return an empty string.
     *
     * @param node
     * @param unused
     * @return
     */
    private String defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return "";
    }
}

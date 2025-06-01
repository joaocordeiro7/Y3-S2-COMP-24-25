package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.specs.util.classmap.FunctionClassMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class JasminGenerator {

    private static final String NL = "\n";
    private static final String TAB = "   ";

    private final OllirResult ollirResult;

    List<Report> reports;

    String code;

    Method currentMethod;

    Limits limits = new Limits();

    private final JasminUtils types;

    private final FunctionClassMap<TreeNode, String> generators;

    public JasminGenerator(OllirResult ollirResult) {
        this.ollirResult = ollirResult;

        reports = new ArrayList<>();
        code = null;
        currentMethod = null;

        types = new JasminUtils(ollirResult);

        this.generators = new FunctionClassMap<>();
        generators.put(ClassUnit.class, this::generateClassUnit);
        generators.put(Method.class, this::generateMethod);
        generators.put(AssignInstruction.class, this::generateAssign);
        generators.put(SingleOpInstruction.class, this::generateSingleOp);
        generators.put(LiteralElement.class, this::generateLiteral);
        generators.put(Operand.class, this::generateOperand);
        generators.put(BinaryOpInstruction.class, this::generateBinaryOp);
        generators.put(ReturnInstruction.class, this::generateReturn);
        generators.put(CallInstruction.class, this::generateCall);
        generators.put(NewInstruction.class, this::generateNewInstruction);
        generators.put(PutFieldInstruction.class, this::generatePutField);
        generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(SingleOpCondInstruction.class, this::generateSingleOpCond);
        generators.put(GotoInstruction.class, this::generateGoto);
        generators.put(OpCondInstruction.class, this::generateOpCond);
        generators.put(UnaryOpInstruction.class, this::generateUnaryOp);
        generators.put(CondBranchInstruction.class, this::generateCondBranch);

    }

    private String apply(TreeNode node) {
        var code = new StringBuilder();
        code.append(generators.apply(node));
        return code.toString();
    }

    public List<Report> getReports() {
        return reports;
    }

    public String build() {
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }
        return code;
    }

    private boolean isZero(Element elem) {
        return elem instanceof LiteralElement lit && lit.getLiteral().equals("0");
    }

    private String generateGoto(GotoInstruction inst) {
        return "goto " + inst.getLabel() + NL;
    }

    private String generateCondBranch(CondBranchInstruction inst) {
        var code = new StringBuilder();
        code.append(apply(inst.getCondition()));
        limits.decStack();
        code.append("ifne ").append(inst.getLabel()).append("\n");
        return code.toString();
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        var code = new StringBuilder();
        var opType = unaryOp.getOperation().getOpType();

        code.append(apply(unaryOp.getOperand()));

        switch (opType) {
            case NOT, NOTB -> {
                String trueLabel = "not_true_" + System.identityHashCode(unaryOp);
                String endLabel = "not_end_" + System.identityHashCode(unaryOp);

                limits.decStack();

                code.append("ifeq ").append(trueLabel).append("\n");
                code.append("iconst_0\n");
                limits.incStack();
                code.append("goto ").append(endLabel).append("\n");
                code.append(trueLabel).append(":\n");
                code.append("iconst_1\n");
                limits.incStack();
                code.append(endLabel).append(":\n");
            }
            default -> throw new NotImplementedException("Unary op not supported: " + opType);
        }
        return code.toString();
    }

    private String generateOpCond(OpCondInstruction inst) {
        var code = new StringBuilder();

        code.append(apply(inst.getOperands().get(0)));
        code.append(apply(inst.getOperands().get(1)));

        limits.decStack();
        limits.decStack();

        String op;
        switch (inst.getCondition().getOperation().getOpType()) {
            case LTH -> op = "if_icmplt";
            case GTH -> op = "if_icmpgt";
            case EQ  -> op = "if_icmpeq";
            case NEQ -> op = "if_icmpne";
            case GTE -> op = "if_icmpge";
            case LTE -> op = "if_icmple";
            default -> throw new NotImplementedException(inst.getCondition().getOperation().getOpType());
        }
        code.append(op).append(" ").append(inst.getLabel()).append("\n");
        return code.toString();
    }

    private String generateSingleOpCond(SingleOpCondInstruction inst) {
        var code = new StringBuilder();
        var condElement = inst.getCondition();

        code.append(apply(condElement.getSingleOperand()));

        limits.decStack();

        code.append("ifne ").append(inst.getLabel()).append("\n");
        return code.toString();
    }

    private String generateGetField(GetFieldInstruction inst) {
        var code = new StringBuilder();

        code.append(apply(inst.getObject()));

        limits.decStack();
        limits.incStack();

        String fieldName = inst.getField().getName();
        String fieldType = types.getJasminType(inst.getField().getType());

        String className = ollirResult.getOllirClass().getClassName();

        code.append("getfield ")
                .append(className)
                .append("/")
                .append(fieldName)
                .append(" ")
                .append(fieldType)
                .append(NL);

        return code.toString();
    }

    private String generatePutField(PutFieldInstruction inst) {
        var code = new StringBuilder();

        code.append(apply(inst.getObject()));
        code.append(apply(inst.getOperands().get(2)));

        limits.decStack();
        limits.decStack();

        String fieldName = inst.getField().getName();
        String fieldType = types.getJasminType(inst.getField().getType());

        String className = ollirResult.getOllirClass().getClassName();

        code.append("putfield ")
                .append(className)
                .append("/")
                .append(fieldName)
                .append(" ")
                .append(fieldType)
                .append(NL);

        return code.toString();
    }

    private String generateNewInstruction(NewInstruction newInst) {
        if (newInst.getReturnType() instanceof ArrayType) {
            var sizeOperand = newInst.getOperands().get(0);
            var code = new StringBuilder();
            code.append(apply(sizeOperand));
            limits.decStack();
            limits.incStack();
            code.append("newarray int\n");
            return code.toString();
        }

        var caller = newInst.getCaller();
        String className;
        if (caller instanceof Operand operand) {
            className = operand.getName();
        } else {
            throw new NotImplementedException("Expected Operand as caller in NewInstruction");
        }

        limits.incStack();

        return "new " + className.replace('.', '/') + "\n";
    }

    private String generateCall(CallInstruction call) {
        var code = new StringBuilder();

        String ownerClass;
        String methodName;
        String invokeInstr;

        if (call instanceof InvokeVirtualInstruction || call instanceof InvokeSpecialInstruction) {
            code.append(apply(call.getCaller()));
            limits.incStack();

            Operand callerOperand = (Operand) call.getCaller();
            ownerClass = ((ClassType) callerOperand.getType()).getName();
            invokeInstr = call instanceof InvokeVirtualInstruction ? "invokevirtual" : "invokespecial";

            limits.decStack();

        } else if (call instanceof InvokeStaticInstruction) {
            if (call.getMethodName() instanceof LiteralElement literal) {
                methodName = literal.getLiteral();
            } else {
                throw new NotImplementedException(call.getMethodName().getClass());
            }

            if (call.getCaller() instanceof Operand operand) {
                String callerName = operand.getName();
                ownerClass = callerName;
            } else {
                throw new NotImplementedException(call.getCaller().getClass());
            }
            invokeInstr = "invokestatic";

        } else if (call instanceof ArrayLengthInstruction) {
            code.append(apply(call.getOperands().get(0)));
            limits.decStack();
            limits.incStack();
            code.append("arraylength").append(NL);
            return code.toString();
        } else if (call instanceof NewInstruction) {
            return generateNewInstruction((NewInstruction) call);
        } else {
            throw new NotImplementedException(call.getClass());
        }

        if (call.getMethodName() instanceof LiteralElement literal) {
            methodName = literal.getLiteral();
        } else {
            throw new NotImplementedException("Method name is not a LiteralElement");
        }

        for (var arg : call.getArguments()) {
            code.append(apply(arg));
        }

        for (int i = 0; i < call.getArguments().size(); i++) {
            limits.decStack();
        }

        boolean returnsValue = !(call.getReturnType() instanceof BuiltinType bt && bt.getKind() == BuiltinKind.VOID);
        if (returnsValue) {
            limits.incStack();
        }

        String params = call.getArguments().stream()
                .map(a -> types.getJasminType(a.getType()))
                .collect(Collectors.joining());
        String returnType = types.getJasminType(call.getReturnType());

        code.append("%s %s/%s(%s)%s".formatted(
                invokeInstr,
                ownerClass.replace('.', '/'),
                methodName,
                params,
                returnType
        )).append(NL);

        return code.toString();
    }

    private String generateClassUnit(ClassUnit classUnit) {
        var code = new StringBuilder();

        var className = ollirResult.getOllirClass().getClassName();
        code.append(".class ").append(className).append(NL).append(NL);

        var fullSuperClass = "java/lang/Object";
        code.append(".super ").append(fullSuperClass).append(NL);

        var defaultConstructor = """
                ;default constructor
                .method public <init>()V
                    aload_0
                    invokespecial %s/<init>()V
                    return
                .end method
                """.formatted(fullSuperClass);
        code.append(defaultConstructor);

        for (var method : ollirResult.getOllirClass().getMethods()) {
            if (method.isConstructMethod()) {
                continue;
            }
            code.append(apply(method));
        }

        return code.toString();
    }

    private String generateMethod(Method method) {
        currentMethod = method;

        var code = new StringBuilder();

        var methodName = method.getMethodName();
        var params = method.getParams().stream()
                .map(p -> types.getJasminType(p.getType()))
                .collect(Collectors.joining());
        var returnType = types.getJasminType(method.getReturnType());
        String signature = "(" + params + ")" + returnType;

        String modifiers = "public";
        if (method.isStaticMethod()) {
            modifiers += " static";
        }

        limits = new Limits();

        code.append("\n.method ").append(modifiers).append(" ").append(methodName).append(signature).append(NL);

        int maxLocal = method.getVarTable().values().stream()
                .mapToInt(v -> v.getVirtualReg())
                .max().orElse(-1) + 1;

        for (var entry : method.getVarTable().entrySet()) {
            limits.updateLocals(entry.getValue().getVirtualReg());
        }

        boolean hasCode = false;

        for (Instruction inst : method.getInstructions()) {
            for (String lbl : method.getLabels(inst)) {
                code.append(TAB).append(lbl).append(":").append(NL);
            }

            if (inst.getInstType() == InstructionType.NOPER) {
                continue;
            }

            hasCode = true;
            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            code.append(instCode);
        }

        if (!hasCode) {
            switch (types.getJasminType(method.getReturnType())) {
                case "V" -> code.append(TAB).append("return").append(NL);
                case "I", "Z" -> {
                    code.append(TAB).append("iconst_0").append(NL);
                    limits.incStack();
                    code.append(TAB).append("ireturn").append(NL);
                    limits.decStack();
                }
                default -> {
                    code.append(TAB).append("aconst_null").append(NL);
                    limits.incStack();
                    code.append(TAB).append("areturn").append(NL);
                    limits.decStack();
                }
            }
        }

        code.append(TAB).append(".limit stack ").append(limits.getMaxStack()).append(NL);
        code.append(TAB).append(".limit locals ").append(limits.getMaxLocals()).append(NL);

        code.append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();
        var rhs = assign.getRhs();
        var lhs = assign.getDest();

        if (rhs instanceof BinaryOpInstruction binOp &&
                binOp.getOperation().getOpType() == OperationType.ADD &&
                binOp.getLeftOperand() instanceof Operand left &&
                binOp.getRightOperand() instanceof LiteralElement lit &&
                lit.getLiteral().equals("1") &&
                lhs instanceof Operand dest &&
                dest.getName().equals(left.getName())
        ) {
            int reg = currentMethod.getVarTable().get(left.getName()).getVirtualReg();
            limits.updateLocals(reg);
            return "iinc " + reg + " 1\n";
        }

        if (rhs instanceof SingleOpInstruction singleOp && singleOp.getSingleOperand() instanceof Operand rhsOp && lhs instanceof Operand dest) {
            for (Instruction inst : currentMethod.getInstructions()) {
                if (inst instanceof AssignInstruction defAssign &&
                        defAssign.getDest() instanceof Operand defDest &&
                        defDest.getName().equals(rhsOp.getName()) &&
                        defAssign.getRhs() instanceof BinaryOpInstruction binOp2 &&
                        binOp2.getOperation().getOpType() == OperationType.ADD &&
                        binOp2.getLeftOperand() instanceof Operand left2 &&
                        binOp2.getRightOperand() instanceof LiteralElement lit2 &&
                        lit2.getLiteral().equals("1") &&
                        dest.getName().equals(left2.getName())
                ) {
                    int reg = currentMethod.getVarTable().get(left2.getName()).getVirtualReg();
                    limits.updateLocals(reg);
                    return "iinc " + reg + " 1\n";
                }
            }
        }

        if (lhs instanceof ArrayOperand arrayOp) {
            var arrayReg = currentMethod.getVarTable().get(arrayOp.getName()).getVirtualReg();
            var indexCode = apply(arrayOp.getIndexOperands().get(0));
            var valueCode = apply(rhs);

            code.append("aload ").append(arrayReg).append("\n");
            limits.incStack();
            code.append(indexCode);
            code.append(valueCode);
            code.append("iastore\n");
            limits.decStack();
            limits.decStack();
            limits.decStack();
            return code.toString();
        }

        if (rhs instanceof SingleOpInstruction singleOp && singleOp.getSingleOperand() instanceof ArrayOperand arrayOp) {
            var arrayReg = currentMethod.getVarTable().get(arrayOp.getName()).getVirtualReg();
            var indexCode = apply(arrayOp.getIndexOperands().get(0));
            var destReg = currentMethod.getVarTable().get(((Operand)lhs).getName()).getVirtualReg();

            code.append("aload ").append(arrayReg).append("\n");
            limits.incStack();
            code.append(indexCode);
            code.append("iaload\n");
            limits.decStack();
            limits.decStack();
            limits.incStack();
            code.append("istore ").append(destReg).append("\n");
            limits.decStack();
            return code.toString();
        }

        if (!(lhs instanceof Operand operand)) {
            throw new NotImplementedException(lhs.getClass());
        }
        var reg = currentMethod.getVarTable().get(operand.getName());
        var type = operand.getType();

        limits.updateLocals(reg.getVirtualReg());

        if (rhs instanceof NewInstruction newInst && type instanceof ArrayType) {
            var sizeOperand = newInst.getOperands().get(1);
            code.append(apply(sizeOperand));
            limits.decStack();
            limits.incStack();
            limits.decStack();
            code.append("newarray int\n");
            code.append("astore ").append(reg.getVirtualReg()).append("\n");
            return code.toString();
        }

        if (rhs instanceof CallInstruction call && call instanceof ArrayLengthInstruction) {
            var arrayOperand = ((ArrayLengthInstruction) call).getOperands().get(0);
            var arrayReg = currentMethod.getVarTable().get(((Operand) arrayOperand).getName()).getVirtualReg();

            limits.updateLocals(arrayReg);
            limits.incStack();
            limits.decStack();
            limits.incStack();
            limits.decStack();

            code.append("aload ").append(arrayReg).append("\n");
            code.append("arraylength\n");
            code.append("istore ").append(reg.getVirtualReg()).append("\n");
            return code.toString();
        }

        if (rhs instanceof BinaryOpInstruction binaryOp) {
            var opType = binaryOp.getOperation().getOpType();

            switch (opType) {
                case LTH, GTH, EQ, NEQ, GTE, LTE -> {
                }
                default -> {
                }
            }
        }

        code.append(apply(rhs));
        limits.decStack();

        String storeInstr;
        int regNum = reg.getVirtualReg();
        if (type instanceof ArrayType || type instanceof ClassType) {
            storeInstr = switch (regNum) {
                case 0 -> "astore_0";
                case 1 -> "astore_1";
                case 2 -> "astore_2";
                case 3 -> "astore_3";
                default -> "astore " + regNum;
            };
        } else {
            storeInstr = switch (regNum) {
                case 0 -> "istore_0";
                case 1 -> "istore_1";
                case 2 -> "istore_2";
                case 3 -> "istore_3";
                default -> "istore " + regNum;
            };
        }
        code.append(storeInstr).append("\n");

        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        limits.incStack();

        try {
            int value = Integer.parseInt(literal.getLiteral());
            return types.getIntConstInstruction(value) + NL;
        } catch (NumberFormatException e) {
            return "ldc " + literal.getLiteral() + NL;
        }
    }

    private String generateOperand(Operand operand) {
        var reg = currentMethod.getVarTable().get(operand.getName());
        if (reg == null) {
            throw new RuntimeException("Variable '" + operand.getName() + "' not found in varTable of method '" + currentMethod.getMethodName() + "'");
        }
        var type = operand.getType();

        limits.incStack();
        limits.updateLocals(reg.getVirtualReg());

        String instr;
        int regNum = reg.getVirtualReg();
        if (type instanceof ArrayType || type instanceof ClassType) {
            instr = switch (regNum) {
                case 0 -> "aload_0";
                case 1 -> "aload_1";
                case 2 -> "aload_2";
                case 3 -> "aload_3";
                default -> "aload " + regNum;
            };
        } else {
            instr = switch (regNum) {
                case 0 -> "iload_0";
                case 1 -> "iload_1";
                case 2 -> "iload_2";
                case 3 -> "iload_3";
                default -> "iload " + regNum;
            };
        }

        return instr + "\n";
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        var code = new StringBuilder();

        code.append(apply(binaryOp.getLeftOperand()));
        code.append(apply(binaryOp.getRightOperand()));

        var opType = binaryOp.getOperation().getOpType();

        switch (opType) {
            case ADD -> {
                limits.decStack();
                limits.decStack();
                limits.incStack();
                code.append("iadd\n");
            }
            case MUL -> {
                limits.decStack();
                limits.decStack();
                limits.incStack();
                code.append("imul\n");
            }
            case SUB -> {
                limits.decStack();
                limits.decStack();
                limits.incStack();
                code.append("isub\n");
            }
            case DIV -> {
                limits.decStack();
                limits.decStack();
                limits.incStack();
                code.append("idiv\n");
            }
            case LTH, GTH, EQ, NEQ, GTE, LTE -> {
                String trueLabel = "cmp_true_" + System.identityHashCode(binaryOp);
                String endLabel = "cmp_end_" + System.identityHashCode(binaryOp);

                if (isZero(binaryOp.getRightOperand())) {
                    code.append(apply(binaryOp.getLeftOperand()));
                    limits.decStack();
                    String cmp = switch (opType) {
                        case LTH -> "iflt";
                        case GTH -> "ifgt";
                        case EQ  -> "ifeq";
                        case NEQ -> "ifne";
                        case GTE -> "ifge";
                        case LTE -> "ifle";
                        default -> throw new NotImplementedException(opType);
                    };
                    code.append(cmp).append(" ").append(trueLabel).append("\n");
                } else if (isZero(binaryOp.getLeftOperand())) {
                    code.append(apply(binaryOp.getRightOperand()));
                    limits.decStack();
                    String cmp = switch (opType) {
                        case LTH -> "ifgt";
                        case GTH -> "iflt";
                        case EQ  -> "ifeq";
                        case NEQ -> "ifne";
                        case GTE -> "ifle";
                        case LTE -> "ifge";
                        default -> throw new NotImplementedException(opType);
                    };
                    code.append(cmp).append(" ").append(trueLabel).append("\n");
                } else {
                    code.append(apply(binaryOp.getLeftOperand()));
                    code.append(apply(binaryOp.getRightOperand()));
                    limits.decStack();
                    limits.decStack();
                    String cmp = switch (opType) {
                        case LTH -> "if_icmplt";
                        case GTH -> "if_icmpgt";
                        case EQ  -> "if_icmpeq";
                        case NEQ -> "if_icmpne";
                        case GTE -> "if_icmpge";
                        case LTE -> "if_icmple";
                        default -> throw new NotImplementedException(opType);
                    };
                    code.append(cmp).append(" ").append(trueLabel).append("\n");
                }

                code.append("iconst_0\n");
                limits.incStack();
                code.append("goto ").append(endLabel).append("\n");
                code.append(trueLabel).append(":\n");
                code.append("iconst_1\n");
                code.append(endLabel).append(":\n");
            }
            default -> throw new NotImplementedException(opType);
        }

        return code.toString();
    }

    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();

        var exprOpt = returnInst.getOperand();
        if (exprOpt.isPresent()) {
            var expr = exprOpt.get();
            code.append(apply(expr));
            limits.decStack();
            var type = returnInst.getReturnType();
            var jasminType = types.getJasminType(type);

            if (jasminType.equals("I") || jasminType.equals("Z")) {
                code.append("ireturn").append(NL);
            } else if (jasminType.equals("V")) {
                code.append("return").append(NL);
            } else {
                code.append("areturn").append(NL);
            }
        } else {
            code.append("return").append(NL);
        }

        return code.toString();
    }
}
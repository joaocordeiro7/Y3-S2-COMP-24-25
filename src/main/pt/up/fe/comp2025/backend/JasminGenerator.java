package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.specs.util.classmap.FunctionClassMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.specs.comp.ollir.OperationType.LTH;

/**
 * Generates Jasmin code from an OllirResult.
 * <p>
 * One JasminGenerator instance per OllirResult.
 */
public class JasminGenerator {

    private static final String NL = "\n";
    private static final String TAB = "   ";

    private final OllirResult ollirResult;

    List<Report> reports;

    String code;

    Method currentMethod;

    private final JasminUtils types;

    private final FunctionClassMap<TreeNode, String> generators;

    int labelCounter = 0;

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

    }

    private String apply(TreeNode node) {
        var code = new StringBuilder();

        // Print the corresponding OLLIR code as a comment
        //code.append("; ").append(node).append(NL);

        code.append(generators.apply(node));

        return code.toString();
    }


    public List<Report> getReports() {
        return reports;
    }

    public String build() {

        // This way, build is idempotent
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }
    private String generateGoto(GotoInstruction inst) {
        return "goto " + inst.getLabel() + NL;
    }

    private String generateOpCond(OpCondInstruction inst) {
        var code = new StringBuilder();
        // Load left and right operands
        code.append(apply(inst.getOperands().get(0)));
        code.append(apply(inst.getOperands().get(1)));

        // Choose the correct Jasmin conditional jump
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
        // Load the operand (should be boolean)
        code.append(apply(inst.getCondition()));
        // Jasmin expects 0=false, nonzero=true, so use ifne (if not equal to zero)
        code.append("ifne ").append(inst.getLabel()).append(NL);
        return code.toString();
    }

    private String generateGetField(GetFieldInstruction inst) {
        var code = new StringBuilder();

        // Load object reference (e.g., 'this')
        code.append(apply(inst.getObject()));

        // Get field name and type
        String fieldName = inst.getField().getName();
        String fieldType = types.getJasminType(inst.getField().getType());

        // Get class name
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

        // Load object reference (e.g., 'this')
        code.append(apply(inst.getObject()));

        // Load value to store
        code.append(apply(inst.getOperands().get(2)));

        // Get field name and type
        String fieldName = inst.getField().getName();
        String fieldType = types.getJasminType(inst.getField().getType());

        // Get class name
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
        // The caller holds the class name for the new instruction
        var caller = newInst.getCaller();
        String className;
        if (caller instanceof Operand operand) {
            className = operand.getName();
        } else {
            throw new NotImplementedException("Expected Operand as caller in NewInstruction");
        }

        return "new " + className.replace('.', '/') + NL + "dup" + NL;
    }

    private String generateCall(CallInstruction call) {
        var code = new StringBuilder();

        String ownerClass;
        String methodName;
        String invokeInstr;

        if (call instanceof InvokeVirtualInstruction || call instanceof InvokeSpecialInstruction) {
            // Load object reference
            code.append(apply(call.getCaller()));
            Operand callerOperand = (Operand) call.getCaller();
            ownerClass = ((org.specs.comp.ollir.type.ClassType) callerOperand.getType()).getName();
            invokeInstr = call instanceof InvokeVirtualInstruction ? "invokevirtual" : "invokespecial";
        } else if (call instanceof InvokeStaticInstruction) {
            // Get method name
            if (call.getMethodName() instanceof LiteralElement literal) {
                methodName = literal.getLiteral();
            } else {
                throw new NotImplementedException(call.getMethodName().getClass());
            }

            // Special case for io.print
            if (call.getCaller() instanceof Operand operand
                    && operand.getName().equals("io")
                    && methodName.equals("print")) {
                ownerClass = "io";
            } else if (call.getCaller() instanceof Operand operand) {
                ownerClass = operand.getName();
            } else {
                throw new NotImplementedException(call.getCaller().getClass());
            }
            invokeInstr = "invokestatic";
        } else if (call instanceof ArrayLengthInstruction) {
            code.append("arraylength").append(NL);
            return code.toString();
        } else if (call instanceof NewInstruction) {
            // Already handled in generateNewInstruction
            return generateNewInstruction((NewInstruction) call);
        } else {
            throw new NotImplementedException(call.getClass());
        }

        // Get method name
        if (call.getMethodName() instanceof LiteralElement literal) {
            methodName = literal.getLiteral();
        } else {
            throw new NotImplementedException("Method name is not a LiteralElement");
        }

        // Load arguments
        for (var arg : call.getArguments()) {
            code.append(apply(arg));
        }

        // Build method signature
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

        // generate class name
        var className = ollirResult.getOllirClass().getClassName();
        code.append(".class ").append(className).append(NL).append(NL);

        // TODO: When you support 'extends', this must be updated
        var fullSuperClass = "java/lang/Object";

        code.append(".super ").append(fullSuperClass).append(NL);

        // generate a single constructor method
        var defaultConstructor = """
                ;default constructor
                .method public <init>()V
                    aload_0
                    invokespecial %s/<init>()V
                    return
                .end method
                """.formatted(fullSuperClass);
        code.append(defaultConstructor);

        // generate code for all other methods
        for (var method : ollirResult.getOllirClass().getMethods()) {

            // Ignore constructor, since there is always one constructor
            // that receives no arguments, and has been already added
            // previously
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

        code.append("\n.method ").append(modifiers).append(" ").append(methodName).append(signature).append(NL);

        // Compute .limit locals
        int maxLocal = 0;
        for (var entry : method.getVarTable().entrySet()) {
            int index = entry.getValue().getVirtualReg();
            if (index > maxLocal) maxLocal = index;
        }
        maxLocal += 1; // Locals are 0-indexed

        // Compute .limit stack (for now, use a small constant, e.g., 2, until you implement full analysis)
        int maxStack = 32;

        code.append(TAB).append(".limit stack ").append(maxStack).append(NL);
        code.append(TAB).append(".limit locals ").append(maxLocal).append(NL);

        boolean hasCode = false;

        for (Instruction inst : method.getInstructions()) {
            // Emit all labels for this instruction
            for (String lbl : method.getLabels(inst)) {
                code.append(TAB).append(lbl).append(":").append(NL);
            }

            // Skip NOPER instructions (they are just label placeholders)
            if (inst.getInstType() == InstructionType.NOPER) {
                continue;
            }

            hasCode = true;
            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));
            code.append(instCode);
        }

        // Fallback: if no code emitted, ensure a valid return exists
        if (!hasCode) {
            switch (types.getJasminType(method.getReturnType())) {
                case "V" -> code.append(TAB).append("return").append(NL);
                case "I", "Z" -> {
                    code.append(TAB).append("iconst_0").append(NL);
                    code.append(TAB).append("ireturn").append(NL);
                }
                default -> {
                    code.append(TAB).append("aconst_null").append(NL);
                    code.append(TAB).append("areturn").append(NL);
                }
            }
        }

        code.append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();
        code.append(apply(assign.getRhs()));

        var lhs = assign.getDest();
        if (!(lhs instanceof Operand)) {
            throw new NotImplementedException(lhs.getClass());
        }
        var operand = (Operand) lhs;
        var reg = currentMethod.getVarTable().get(operand.getName());
        var type = operand.getType();

        String instr;
        if (type instanceof org.specs.comp.ollir.type.ArrayType || type instanceof org.specs.comp.ollir.type.ClassType) {
            instr = "astore";
        } else {
            instr = "istore";
        }
        code.append(instr).append(" ").append(reg.getVirtualReg()).append(NL);
        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        try {
            int value = Integer.parseInt(literal.getLiteral());
            return types.getIntConstInstruction(value) + NL;
        } catch (NumberFormatException e) {
            // For non-integer literals (e.g., strings)
            return "ldc " + literal.getLiteral() + NL;
        }
    }

    private String generateOperand(Operand operand) {
        var reg = currentMethod.getVarTable().get(operand.getName());
        var type = operand.getType();

        String instr;
        if (type instanceof org.specs.comp.ollir.type.ArrayType || type instanceof org.specs.comp.ollir.type.ClassType) {
            instr = "aload";
        } else {
            instr = "iload";
        }
        return instr + " " + reg.getVirtualReg() + NL;
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        var code = new StringBuilder();

        // load values on the left and on the right
        code.append(apply(binaryOp.getLeftOperand()));
        code.append(apply(binaryOp.getRightOperand()));

        var opType = binaryOp.getOperation().getOpType();

        switch (opType) {
            case ADD -> code.append("iadd\n");
            case MUL -> code.append("imul\n");
            case LTH -> {
                // Compare and push 1 if less, 0 otherwise
                String trueLabel = "lt_true_" + System.identityHashCode(binaryOp);
                String endLabel = "lt_end_" + System.identityHashCode(binaryOp);
                code.append("if_icmplt ").append(trueLabel).append("\n");
                code.append("iconst_0\n");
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
            // void return
            code.append("return").append(NL);
        }

        return code.toString();
    }
}
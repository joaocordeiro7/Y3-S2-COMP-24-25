package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.Operand;
import org.specs.comp.ollir.inst.*;

import java.util.*;

public class LivenessAnalyzer {

    private final List<Instruction> instructions;

    private final Map<Instruction, Set<String>> use = new HashMap<>();
    private final Map<Instruction, Set<String>> def = new HashMap<>();
    private final Map<Instruction, Set<String>> in = new HashMap<>();
    private final Map<Instruction, Set<String>> out = new HashMap<>();
    private final Map<Instruction, List<Instruction>> successors = new HashMap<>();

    public LivenessAnalyzer(List<Instruction> instructions) {
        this.instructions = instructions;
        initialize();
        computeLiveness();
    }

    private void initialize() {
        for (int i = instructions.size() - 1; i >= 0; i--) {
            Instruction instr = instructions.get(i);

            Set<String> useSet = new HashSet<>();
            Set<String> defSet = new HashSet<>();

            if (instr instanceof AssignInstruction assignInstr) {
                Instruction rhs = assignInstr.getRhs();
                useSet.addAll(getUsedVars(rhs));

                Element dest = assignInstr.getDest();
                if (dest instanceof Operand operand && !operand.isLiteral()) {
                    defSet.add(operand.getName());
                }
            } else if (instr instanceof CallInstruction callInstr) {
                for (Element arg : callInstr.getArguments()) {
                    if (arg instanceof Operand operand && !operand.isLiteral()) {
                        useSet.add(operand.getName());
                    }
                }
            } else if (instr instanceof ReturnInstruction ret) {
                ret.getOperand().ifPresent(op -> {
                    if (op instanceof Operand operand && !operand.isLiteral()) {
                        useSet.add(operand.getName());
                    }
                });
            }

            this.use.put(instr, useSet);
            this.def.put(instr, defSet);
            in.put(instr, new HashSet<>());
            out.put(instr, new HashSet<>());

            List<Instruction> succs = new ArrayList<>();
            if (i + 1 < instructions.size()) {
                succs.add(instructions.get(i + 1));
            }
            successors.put(instr, succs);
        }
    }

    private Set<String> getUsedVars(Instruction rhs) {
        Set<String> vars = new HashSet<>();

        if (rhs instanceof BinaryOpInstruction binOp) {
            for (Element op : List.of(binOp.getLeftOperand(), binOp.getRightOperand())) {
                if (!op.isLiteral()) {
                    vars.add(((Operand) op).getName());
                }
            }
        } else if (rhs instanceof UnaryOpInstruction unOp) {
            Element operand = unOp.getOperand();
            if (!operand.isLiteral()) {
                vars.add(((Operand) operand).getName());
            }
        } else if (rhs instanceof CallInstruction call) {
            for (Element arg : call.getArguments()) {
                if (!arg.isLiteral()) {
                    vars.add(((Operand) arg).getName());
                }
            }
        }

        return vars;
    }

    private void computeLiveness() {
        boolean changed;
        do {
            changed = false;

            for (int i = instructions.size() - 1; i >= 0; i--) {
                Instruction instr = instructions.get(i);

                Set<String> newOut = new HashSet<>();
                for (Instruction succ : successors.get(instr)) {
                    newOut.addAll(in.get(succ));
                }

                Set<String> newIn = new HashSet<>(use.get(instr));
                Set<String> outMinusDef = new HashSet<>(newOut);
                outMinusDef.removeAll(def.get(instr));
                newIn.addAll(outMinusDef);

                if (!newIn.equals(in.get(instr)) || !newOut.equals(out.get(instr))) {
                    in.put(instr, newIn);
                    out.put(instr, newOut);
                    changed = true;
                }
            }

        } while (changed);
    }


    public Set<String> getIn(Instruction instr) { return in.get(instr); }
    public Set<String> getOut(Instruction instr) { return out.get(instr); }
    public Set<String> getDef(Instruction instr) { return def.get(instr); }

}

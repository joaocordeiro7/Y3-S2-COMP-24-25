package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.specs.util.collections.AccumulatorMap;

import pt.up.fe.comp2025.ast.TypeUtils;
import static pt.up.fe.comp2025.ast.Kind.*;

/**
 * Utility methods related to the optimization middle-end.
 */
public class OptUtils {

    private final AccumulatorMap<String> temporaries;

    public OptUtils() {
        this.temporaries = new AccumulatorMap<>();
    }

    public String nextTemp() {
        return nextTemp("tmp");
    }

    public String nextTemp(String prefix) {
        return prefix + (temporaries.add(prefix) - 1);
    }

    public String toOllirType(JmmNode typeNode) {
        TYPE.checkOrThrow(typeNode);
        return toOllirType(TypeUtils.convertType(typeNode));
    }

    public String toOllirType(Type type) {
        String baseType = switch (type.getName()) {
            case "int" -> "i32";
            case "boolean" -> "bool";
            case "void" -> "V";
            default -> type.getName();
        };

        return (type.isArray() ? ".array." : ".") + baseType;
    }
}

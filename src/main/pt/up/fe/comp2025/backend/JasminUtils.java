package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import java.util.HashMap;
import java.util.Map;

public class JasminUtils {

    private final OllirResult ollirResult;

    public JasminUtils(OllirResult ollirResult) {
        // Can be useful to have if you expand this class with more methods
        this.ollirResult = ollirResult;
    }


    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }

    public String getJasminType(Type type) {
        boolean isArray = false;
        if (type instanceof ArrayType) {
            isArray = true;
            type = ((ArrayType) type).getElementType();
        }

        String base;
        if (type instanceof BuiltinType) {
            BuiltinKind kind = ((BuiltinType) type).getKind();
            switch (kind) {
                case INT32: base = "I"; break;
                case BOOLEAN: base = "Z"; break;
                case VOID: base = "V"; break;
                case STRING: base = "Ljava/lang/String;"; break;
                default: throw new NotImplementedException(kind);
            }
        } else if (type instanceof ClassType) {
            base = "L" + ((ClassType) type).getName().replace('.', '/') + ";";
        } else {
            throw new NotImplementedException(type.getClass());
        }

        return isArray ? "[" + base : base;
    }

    public String getIntConstInstruction(int value) {
        if (value >= -1 && value <= 5) return "iconst_" + value;
        if (value >= -128 && value <= 127) return "bipush " + value;
        if (value >= -32768 && value <= 32767) return "sipush " + value;
        return "ldc " + value;
    }
}

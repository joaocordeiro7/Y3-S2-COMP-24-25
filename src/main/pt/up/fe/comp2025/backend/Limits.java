package pt.up.fe.comp2025.backend;

public class Limits {
    private int currentStack = 0;
    private int maxStack = 0;
    private int maxLocals = 0;

    public void incStack() {
        currentStack++;
        if (currentStack > maxStack) {
            maxStack = currentStack;
        }
    }

    public void decStack() {
        currentStack--;
    }

    public void updateLocals(int newLocalIndex) {
        if (newLocalIndex >= maxLocals) {
            maxLocals = newLocalIndex + 1;
        }
    }

    public int getMaxStack() {
        return maxStack;
    }

    public int getMaxLocals() {
        return maxLocals;
    }

    public int getHighestLocal() {
        return maxLocals - 1;
    }
}

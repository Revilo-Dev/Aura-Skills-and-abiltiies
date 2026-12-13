package net.revilodev.aura.client;

public final class GuiMouse {
    public static final int LEFT = 1;
    public static final int RIGHT = 3;

    private GuiMouse() {
    }

    public static boolean isLeft(int button) {
        return button == LEFT;
    }

    public static boolean isRight(int button) {
        return button == RIGHT;
    }
}

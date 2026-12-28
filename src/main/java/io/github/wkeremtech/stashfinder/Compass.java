package io.github.wkeremtech.stashfinder;

/** Which way to turn to reach a spot, as a small arrow. */
public final class Compass {
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private Compass() {
    }

    /** @param yaw the game's own: 0 looks south, 90 looks west */
    public static String arrow(double dx, double dz, float yaw) {
        double target = Math.toDegrees(Math.atan2(-dx, dz));
        double turn = ((target - yaw) % 360 + 360) % 360;
        return ARROWS[(int) Math.round(turn / 45) % 8];
    }
}

package net.gasharaujo.soultech;

final class VisualMotion {
    static final int POSES = 16;
    static final int GEAR_STRIDE = 128;
    static final int WORN = 10000;
    static final int CRANK = 10100;
    static final int HELMET_CHAMBER = 10300;

    static float crankAngle(long ready, long tick, float partialTick) {
        long remaining = ready > tick ? ready - tick : 0;
        if (remaining == 0 || remaining > GearState.WIND_TICKS) return 0;
        return (GearState.WIND_TICKS - remaining + partialTick) * (720f / GearState.WIND_TICKS);
    }

    static final class Rotor {
        private long sample;
        private double turns;

        int phase(long now, boolean mining) {
            if (sample != 0) {
                double seconds = Math.max(0, Math.min(.2, (now - sample) * 1e-9));
                turns = (turns + seconds * (mining ? 2.25 : .30)) % 1;
            }
            sample = now;
            return (int) (turns * POSES);
        }
    }

    private VisualMotion() {}
}

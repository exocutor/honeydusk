package honeydusk;

public final class Clock {
    private static final double RATE = Double.parseDouble(System.getProperty("honeydusk.clock-rate", "1"));
    private static final long BEGAN = System.nanoTime();

    private Clock() {}

    public static long nanos() {
        long now = System.nanoTime();
        return RATE == 1.0 ? now : BEGAN + (long) ((now - BEGAN) * RATE);
    }

    public static long millis() { return nanos() / 1_000_000L; }

    public static final class Even {
        private double time = Double.NaN;
        private long read;

        public double at(double world, boolean paused) {
            long now = nanos();
            double passed = Math.min(0.25, (now - read) / 1.0e9);
            var level = net.minecraft.client.Minecraft.getInstance().level;
            double rate = level == null ? 20.0 : level.tickRateManager().runsNormally() ? level.tickRateManager().tickrate() : 0.0;
            read = now;
            if (Double.isNaN(time) || Math.abs(world - time) > Math.max(60.0, rate * 3.0)) time = world;
            else if (!paused) time += passed * rate + (world - time) * Math.min(1.0, passed * 0.5);
            return time;
        }
    }
}

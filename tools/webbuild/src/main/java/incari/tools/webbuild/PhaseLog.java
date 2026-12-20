package incari.tools.webbuild;

import org.teavm.vm.TeaVMPhase;
import org.teavm.vm.TeaVMProgressFeedback;
import org.teavm.vm.TeaVMProgressListener;

/**
 * TeaVM's phases and progress, with the heap in use, for {@code -Pteavm.verbose}: TeaVM reports
 * them here, not to its log, so without this a build that runs out of memory shows no phase.
 */
final class PhaseLog implements TeaVMProgressListener {

    private TeaVMPhase phase = TeaVMPhase.DEPENDENCY_ANALYSIS;
    private int total;
    private int lastTenth = -1;
    private final long start = System.nanoTime();

    @Override
    public TeaVMProgressFeedback phaseStarted(TeaVMPhase phase, int count) {
        this.phase = phase;
        this.total = count;
        this.lastTenth = -1;
        print("started (" + count + " steps)");
        return TeaVMProgressFeedback.CONTINUE;
    }

    @Override
    public TeaVMProgressFeedback progressReached(int progress) {
        // Dependency analysis reports no total: a line every 5,000 steps instead.
        int tenth = total > 0 ? (int) (10L * progress / total) : progress / 5_000;
        if (tenth != lastTenth) {
            lastTenth = tenth;
            print(progress + "/" + total);
        }
        return TeaVMProgressFeedback.CONTINUE;
    }

    private void print(String what) {
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) >> 20;
        long seconds = (System.nanoTime() - start) / 1_000_000_000L;
        System.out.println("    [" + seconds + " s] " + phase + " " + what + ", heap " + usedMb + " MB of "
                + (runtime.maxMemory() >> 20) + " MB");
    }
}

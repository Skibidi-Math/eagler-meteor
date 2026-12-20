package incari.client.memory;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Light arrays given back go to use again only from a later frame, and not under a reader. */
class LightArraysTest {

    @Test
    void anEmptyPoolMakesNewArrays() {
        LightArrays.Pool pool = new LightArrays.Pool();
        byte[] array = pool.take();
        assertThat(array).hasSize(LightArrays.SIZE);
        assertThat(pool.made).isEqualTo(1);
        assertThat(pool.reused).isZero();
    }

    @Test
    void anArrayGivenBackIsUsedAgainFromTheNextFrame() {
        LightArrays.Pool pool = new LightArrays.Pool();
        byte[] array = pool.take();
        pool.release(array);
        assertThat(pool.take()).isNotSameAs(array);
        pool.frame();
        assertThat(pool.take()).isSameAs(array);
        assertThat(pool.reused).isEqualTo(1);
    }

    @Test
    void aReaderThatBeganByTheFrameOfTheReleaseHoldsItBack() {
        LightArrays.Pool pool = new LightArrays.Pool();
        byte[] array = new byte[LightArrays.SIZE];
        long reader = pool.readStarted();
        pool.release(array);
        pool.frame();
        pool.frame();
        assertThat(pool.readyCount()).isZero();
        assertThat(pool.waitingCount()).isEqualTo(1);
        pool.readFinished(reader);
        pool.frame();
        assertThat(pool.take()).isSameAs(array);
    }

    @Test
    void aReaderThatBeganAfterTheReleaseDoesNot() {
        LightArrays.Pool pool = new LightArrays.Pool();
        byte[] array = new byte[LightArrays.SIZE];
        pool.release(array);
        pool.frame();
        pool.readStarted();
        pool.frame();
        assertThat(pool.take()).isSameAs(array);
    }

    @Test
    void aReaderHoldsBackOnlyWhatWasGivenBackByItsFrame() {
        LightArrays.Pool pool = new LightArrays.Pool();
        byte[] early = new byte[LightArrays.SIZE];
        byte[] late = new byte[LightArrays.SIZE];
        pool.release(early);
        pool.frame();
        long reader = pool.readStarted();
        pool.release(late);
        pool.frame();
        assertThat(pool.readyCount()).isEqualTo(1);
        assertThat(pool.take()).isSameAs(early);
        pool.readFinished(reader);
        pool.frame();
        assertThat(pool.take()).isSameAs(late);
    }

    @Test
    void keepsAtMostItsLimitAndOnlyLightSizedArrays() {
        LightArrays.Pool pool = new LightArrays.Pool();
        pool.release(new byte[16]);
        for (int i = 0; i < LightArrays.MOST_KEPT + 10; i++) {
            pool.release(new byte[LightArrays.SIZE]);
        }
        assertThat(pool.waitingCount()).isEqualTo(LightArrays.MOST_KEPT);
        pool.frame();
        assertThat(pool.readyCount()).isEqualTo(LightArrays.MOST_KEPT);
        assertThat(pool.waitingCount()).isZero();
    }
}

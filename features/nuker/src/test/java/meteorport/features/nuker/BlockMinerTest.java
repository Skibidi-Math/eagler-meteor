package meteorport.features.nuker;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import meteorport.MeteorGame;
import meteorport.game.BlockStateView;
import meteorport.game.SelfView;
import meteorport.util.BlockMiner;
import org.junit.jupiter.api.Test;

class BlockMinerTest {

    private final List<String> sent = new ArrayList<>();
    private final MeteorGame game = fake(MeteorGame.class, (name, args) -> {
        sent.add(args[0] + " " + args[1]);
        return null;
    });
    private final BlockStateView stone = fake(BlockStateView.class, (name, args) -> 1.5f);

    private static SelfView player(String gameMode) {
        return fake(SelfView.class, (name, args) -> name.equals("gameMode") ? gameMode : 0.0);
    }

    @Test
    void survivalBreaksOneSlowBlockAtATime() {
        BlockMiner miner = new BlockMiner();
        SelfView self = player("survival");
        assertThat(miner.mine(game, self, stone, 1, 0, 0)).isTrue();
        assertThat(miner.mine(game, self, stone, 1, 0, 0)).isTrue();
        assertThat(miner.mine(game, self, stone, 2, 0, 0)).isFalse();
        assertThat(sent).containsExactly("start 1", "stop 1");
    }

    @Test
    void creativeSendsOnePacketForEveryBlock() {
        BlockMiner miner = new BlockMiner();
        SelfView self = player("creative");
        miner.mine(game, self, stone, 1, 0, 0);
        miner.mine(game, self, stone, 2, 0, 0);
        assertThat(sent).containsExactly("start 1", "start 2");
    }

    @Test
    void blocksOutOfReachAreLeftAlone() {
        assertThat(new BlockMiner().mine(game, player("creative"), stone, 9, 0, 0))
                .isFalse();
        assertThat(sent).isEmpty();
    }

    private interface Answer {
        Object answer(String method, Object[] args);
    }

    private static <T> T fake(Class<T> type, Answer answer) {
        return type.cast(Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] {type},
                (proxy, method, args) -> answer.answer(method.getName(), args)));
    }
}

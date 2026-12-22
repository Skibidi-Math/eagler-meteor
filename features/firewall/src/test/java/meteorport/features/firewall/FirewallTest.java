package meteorport.features.firewall;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import meteorport.features.firewall.Firewall.Action;
import org.junit.jupiter.api.Test;

class FirewallTest {

    @Test
    void rulesParseIntoPairsAndDropBrokenOnes() {
        Map<String, Action> table = Firewall.parse("chat=log, all=drop, junk, x=, =log, bad=walk");
        assertThat(table)
                .containsOnlyKeys("chat", "all")
                .containsEntry("chat", Action.LOG)
                .containsEntry("all", Action.DROP);
        assertThat(Firewall.parse("")).isEmpty();
        assertThat(Firewall.parse(null)).isEmpty();
    }

    @Test
    void aPacketNameRuleBeatsTheWildcard() {
        Map<String, Action> table = Firewall.parse("all=drop, chat=allow");
        assertThat(Firewall.resolve(table, "net.minecraft.network.protocol.game.ServerboundChatPacket"))
                .isEqualTo(Action.ALLOW);
        // The shipped mod's quirk: an unnamed packet never falls to a wildcard DROP.
        assertThat(Firewall.resolve(table, "net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$Pos"))
                .isNull();
    }

    @Test
    void wildcardDelayAndLogStillReachUnnamedPackets() {
        Map<String, Action> table = Firewall.parse("all=delay, chat=log");
        assertThat(Firewall.resolve(table, "net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$Pos"))
                .isEqualTo(Action.DELAY);
        assertThat(Firewall.resolve(table, "net.minecraft.network.protocol.game.ServerboundChatPacket"))
                .isEqualTo(Action.LOG);
    }

    @Test
    void aNestedKindsRuleNamesOnlyThatKind() {
        Map<String, Action> table = Firewall.parse("moveplayer.pos=log, all=allow");
        assertThat(Firewall.resolve(table, "net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$Pos"))
                .isEqualTo(Action.LOG);
        assertThat(Firewall.resolve(table, "net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$PosRot"))
                .isEqualTo(Action.ALLOW);
    }

    @Test
    void unmatchedPacketsPassWhenNoWildcardNamesThem() {
        assertThat(Firewall.resolve(Firewall.parse("chat=log"), "ServerboundHelloPacket"))
                .isNull();
        assertThat(Firewall.resolve(Firewall.parse(""), "ServerboundHelloPacket"))
                .isNull();
    }

    @Test
    void namesStripTheBoundLeadAndPacketTail() {
        assertThat(Firewall.shortName("net.minecraft.network.protocol.game.ServerboundChatPacket"))
                .isEqualTo("Chat");
        assertThat(Firewall.shortName("ServerboundMovePlayerPacket$Pos")).isEqualTo("MovePlayer.Pos");
        assertThat(Firewall.shortName("ClientboundLevelParticlesPacket")).isEqualTo("LevelParticles");
        assertThat(Firewall.shortName("net.minecraft.network.protocol.game.ServerboundContainerClickPacket$1"))
                .isEqualTo("ContainerClick.1");
    }
}

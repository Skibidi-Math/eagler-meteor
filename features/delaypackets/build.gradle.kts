// Delay Packets: DupersUnited's PacketDelayModule (its GuiPacketDelayManager).
// A Meteor port module: it sees the port layer and nothing else (docs/meteor/CONVENTIONS.md).
plugins {
    `java-library`
}

dependencies {
    api(project(":meteor"))

    testImplementation(testFixtures(project(":framework")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
    testRuntimeOnly(libs.junit.launcher)
}

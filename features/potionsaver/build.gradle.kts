plugins {
    `java-library`
}

// PotionSaver: Freezes your potion timers while you stand still.
// A Meteor port module: it sees the port layer and nothing else (docs/meteor/CONVENTIONS.md).
dependencies {
    api(project(":meteor"))

    testImplementation(testFixtures(project(":framework")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
}

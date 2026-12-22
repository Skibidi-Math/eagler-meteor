plugins {
    `java-library`
}

// PayAll: Scans the online players and pays each of them.
// A Meteor port module: it sees the port layer and nothing else (docs/meteor/CONVENTIONS.md).
dependencies {
    api(project(":meteor"))

    testImplementation(testFixtures(project(":framework")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
    testRuntimeOnly(libs.junit.launcher)
}

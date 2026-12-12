plugins {
    `java-library`
}

// The Meteor port layer: Meteor's module semantics on Incari's framework (docs/meteor/).
// It adds the game facade the port's modules need (entities, packets, rotations, inventory),
// Meteor's utilities, and the command dispatcher. It depends on the framework and nothing else.
dependencies {
    api(project(":framework"))

    testImplementation(testFixtures(project(":framework")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
}

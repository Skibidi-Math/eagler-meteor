plugins {
    `java-library`
}

// InstantRebreak: Re-breaks blocks the tick they return.
// A Meteor port module: it sees the port layer and nothing else (docs/meteor/CONVENTIONS.md).
dependencies {
    api(project(":meteor"))

    testImplementation(testFixtures(project(":framework")))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj)
}

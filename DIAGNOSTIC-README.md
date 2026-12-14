// DIAGNOSTIC COMMIT - temporary, reverted once the failure is named.
//
// "Build and check" still fails in CI after the boundary fix, the 26.3 API-drift fixes
// and the strictCompile lint fixes, and everything statically verifiable has been verified:
// the whole client source set compiles against the pinned jar, spotless is green, lint is
// clean, 60 unit tests pass locally, and the client's BoundaryTest rules hold. What can still
// fail lives in two places this sandbox cannot run: :client's strictCompile (Error Prone and
// NullAway on the Incari sources, which need the decompiled tree) and the never-run tests of
// render-webgl2, tools/shaders and tools/sprites (they need :client's compiled classes).
// This commit skips exactly those tasks so the next CI run says which half is failing:
// green means strictCompile; still red with these skipped means a test of the vendor-tree
// compiles. Every skipped task is restored in the next commit.

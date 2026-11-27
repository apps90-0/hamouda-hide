# GitHub Actions build fix

The previous workflow failed because Java compilation targeted JVM 1.8 while Kotlin targeted JVM 17.

`app/build.gradle.kts` now explicitly sets both Java source/target compatibility and Kotlin `jvmTarget` to 17. Commit and push this project, then rerun **Android APK** from the Actions tab.

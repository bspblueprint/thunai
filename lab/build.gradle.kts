plugins { kotlin("jvm") version "2.3.21" }
repositories { mavenCentral() }
kotlin { jvmToolchain(21); sourceSets["main"].kotlin.srcDir("stubs"); sourceSets["main"].kotlin.srcDir("src"); sourceSets["main"].kotlin.srcDir("app") }
dependencies {
  implementation("org.robolectric:robolectric:4.16") { exclude(group = "androidx.test"); exclude(group = "androidx.test.ext"); exclude(group = "androidx.test.espresso"); exclude(module = "nativeruntime-dist-compat") }
  implementation("org.robolectric:android-all:15-robolectric-13954326")
  implementation("junit:junit:4.13.2")
  implementation("org.jetbrains.compose.runtime:runtime-desktop:1.7.3") { exclude(group = "androidx.annotation"); exclude(group="androidx.collection") }
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
  implementation("org.apache.commons:commons-compress:1.27.1")
}
tasks.register("cp") { dependsOn("classes"); doLast { File(projectDir, "cp.txt").writeText(sourceSets["main"].runtimeClasspath.asPath) } }
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach { compilerOptions.freeCompilerArgs.addAll("-Xnullability-annotations=@android.annotation:ignore") }
sourceSets { main { java.srcDir("stubs/java") } }

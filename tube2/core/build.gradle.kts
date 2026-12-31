plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
dependencies {
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("com.microsoft.onnxruntime:onnxruntime:1.32.0")
}
tasks.test {
    useJUnitPlatform()
    maxHeapSize = "3g"
    testLogging { events("passed", "failed"); showStandardStreams = true; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    systemProperty("fuzz.n", System.getProperty("fuzz.n") ?: "100000")
    System.getProperty("spleeter.dir")?.let { systemProperty("spleeter.dir", it) }
    System.getProperty("musdb.dir")?.let { systemProperty("musdb.dir", it) }
}

plugins { alias(libs.plugins.kotlin.jvm) }

kotlin { jvmToolchain(17) }

dependencies {
    testImplementation(libs.kotlin.test)   // resolves to kotlin-test-junit5 on the JUnit Platform
}

tasks.test { useJUnitPlatform() }

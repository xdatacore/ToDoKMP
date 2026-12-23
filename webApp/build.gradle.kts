import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.serialization)
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(rootProject.file("shared/src/commonMain/kotlin"))
            dependencies { implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0") }
        }
    }
}

// Publish Kotlin's ES modules directly. The browser needs no webpack runtime or npm imports.
val runtime = layout.buildDirectory.dir("compileSync/wasmJs/main/productionExecutable/kotlin")
val assets = layout.projectDirectory.dir("src/wasmJsMain/resources")
val worker = layout.projectDirectory.file("worker.js")
val site = layout.buildDirectory.dir("site")
tasks.register<Sync>("site") {
    dependsOn("compileProductionExecutableKotlinWasmJs")
    from(assets)
    from(runtime) { include("*.mjs", "*.wasm") }
    inputs.file(worker)
    into(site)
    doLast {
        val root = site.get().asFile
        val names = root.listFiles()!!.map { it.name }.sorted()
        check("ToDoKMP-webApp.wasm" in names && "ToDoKMP-webApp.mjs" in names)
        val digest = MessageDigest.getInstance("SHA-256")
        names.forEach { digest.update(root.resolve(it).readBytes()) }
        val version = digest.digest(worker.asFile.readBytes()).take(10).joinToString("") { "%02x".format(it) }
        root.resolve("sw.js").writeText(worker.asFile.readText().replace("__VERSION__", version)
            .replace("__ASSETS__", names.joinToString(",", "[", "]") { "\"$it\"" }))
    }
}

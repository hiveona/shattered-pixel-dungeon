import org.teavm.gradle.api.OptimizationLevel

// Browser build of Shattered Pixel Dungeon, compiled to JavaScript with gdx-teavm.
// Build:   ./gradlew web:gdx_teavm_web_js_build   (output in web/build/dist/js/webapp)
// Run:     ./gradlew web:gdx_teavm_web_js_run     (serves on http://localhost:8080)

plugins {
    id("com.github.xpenatan.gdx-teavm") version "1.6.2"
}

val gdxTeaVMVersion = "1.6.2"
val appName = rootProject.extra["appName"] as String
val appVersionName = rootProject.extra["appVersionName"] as String
val appVersionCode = rootProject.extra["appVersionCode"] as Int

// gdx-teavm's libraries need Java 17; the shared game code stays on the project's Java version.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

dependencies {
    implementation(project(":core"))
    implementation("com.badlogicgames.gdx:gdx-freetype:${rootProject.extra["gdxVersion"]}")
    implementation("com.github.xpenatan.gdx-teavm:gdx-freetype-web:$gdxTeaVMVersion")
    implementation("com.github.xpenatan.gdx-teavm:gdx-controllers-web:$gdxTeaVMVersion")
}

// Version info is baked into a generated class, since the browser has no jar manifest.
val generatedVersionDir = layout.buildDirectory.dir("generated/version")
val generateVersion = tasks.register("generateVersion") {
    val out = generatedVersionDir
    inputs.property("version", appVersionName)
    inputs.property("code", appVersionCode)
    inputs.property("title", appName)
    outputs.dir(out)
    doLast {
        val f = out.get().file("com/shatteredpixel/shatteredpixeldungeon/web/WebVersion.java").asFile
        f.parentFile.mkdirs()
        f.writeText(
            "package com.shatteredpixel.shatteredpixeldungeon.web;\n" +
            "public final class WebVersion {\n" +
            "  public static final String NAME = \"$appVersionName\";\n" +
            "  public static final int CODE = $appVersionCode;\n" +
            "  public static final String TITLE = \"$appName\";\n" +
            "}\n"
        )
    }
}
sourceSets["main"].java.srcDir(generatedVersionDir)
tasks.named("compileJava") { dependsOn(generateVersion) }

gdxTeaVM {
    assets.from(project(":core").file("src/main/assets"))
    assets.from(project(":desktop").file("src/main/assets"))

    // Save files and bundles restore game objects by class name, so every game class needs reflection data.
    reflection("com.shatteredpixel.shatteredpixeldungeon.**")
    reflection("com.watabou.**")
    reflection("com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator")

    js {
        mainClass.set("com.shatteredpixel.shatteredpixeldungeon.web.WebLauncher")
        htmlTitle.set(appName)
        optimization.set(OptimizationLevel.BALANCED)
        obfuscated.set(true)
        // TeaVM compiles in a separate process; the whole game needs far more than the 1 GB default
        outOfProcess.set(true)
        processMemory.set(8192)
    }
}

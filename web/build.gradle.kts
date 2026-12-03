import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.teavm.gradle.api.OptimizationLevel
import java.lang.reflect.Modifier
import java.net.URLClassLoader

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
val gdxVersion = rootProject.extra["gdxVersion"] as String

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
    implementation("com.badlogicgames.gdx:gdx-freetype:$gdxVersion")
    implementation("com.github.xpenatan.gdx-teavm:gdx-freetype-web:$gdxTeaVMVersion")
    implementation("com.github.xpenatan.gdx-teavm:gdx-controllers-web:$gdxTeaVMVersion")
}

// ---------------------------------------------------------------------------------------------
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

// ---------------------------------------------------------------------------------------------
// The game creates objects from class names (save files, item generation, buffs...).
// Full TeaVM reflection for ~2000 classes is far too heavy, so instead we generate a plain Java
// lookup table (WebReflection) of every public game class, used via Reflection.provider.
val generatedReflectionDir = layout.buildDirectory.dir("generated/reflection")
val gameClassDirs = listOf("SPD-classes", "core", "services").map { rootProject.file("$it/build/classes/java/main") }
val externalJars = configurations.runtimeClasspath.get().incoming.artifactView {
    componentFilter { it is ModuleComponentIdentifier }
}.files

val generateReflection = tasks.register("generateReflection") {
    dependsOn(":SPD-classes:classes", ":core:classes", ":services:classes")
    val out = generatedReflectionDir
    val dirs = gameClassDirs
    val jars = externalJars
    inputs.files(dirs)
    inputs.files(jars)
    outputs.dir(out)
    doLast {
        val urls = (dirs + jars.files).map { it.toURI().toURL() }.toTypedArray()
        val loader = URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
        val binaryNames = sortedSetOf<String>()
        for (d in dirs) {
            if (!d.isDirectory) continue
            d.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".class") && it.name != "module-info.class" && it.name != "package-info.class" }
                .forEach { binaryNames += it.relativeTo(d).path.removeSuffix(".class").replace(File.separatorChar, '.') }
        }

        val known = ArrayList<Pair<String, String>>()   // binary name -> source name
        val instantiable = ArrayList<String>()          // source names with a public no-arg constructor
        for (n in binaryNames) {
            try {
                val c = Class.forName(n, false, loader)
                if (c.isAnonymousClass || c.isLocalClass || c.isSynthetic) continue
                val canon = c.canonicalName ?: continue
                var e: Class<*>? = c
                var accessible = true
                while (e != null) {
                    if (!Modifier.isPublic(e.modifiers)) { accessible = false; break }
                    e = e.enclosingClass
                }
                if (!accessible) continue
                known += n to canon
                val m = c.modifiers
                if (c.isInterface || c.isEnum || c.isAnnotation || Modifier.isAbstract(m)) continue
                if (c.isMemberClass && !Modifier.isStatic(m)) continue
                val ctor = try { c.getConstructor() } catch (t: Throwable) { null } ?: continue
                if (ctor.exceptionTypes.any { !RuntimeException::class.java.isAssignableFrom(it) && !Error::class.java.isAssignableFrom(it) }) continue
                instantiable += canon
            } catch (t: Throwable) {
                logger.info("generateReflection: skipping $n ($t)")
            }
        }
        loader.close()
        logger.lifecycle("generateReflection: ${known.size} classes, ${instantiable.size} instantiable")

        fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        val sb = StringBuilder()
        sb.append("package com.shatteredpixel.shatteredpixeldungeon.web;\n\n")
        sb.append("// GENERATED by web/build.gradle.kts (generateReflection). Do not edit.\n")
        sb.append("@SuppressWarnings({\"unchecked\", \"rawtypes\", \"deprecation\"})\n")
        sb.append("public final class WebReflection implements com.watabou.utils.Reflection.Provider {\n\n")
        // each table sits in its own holder class so no single static initializer hits the 64KB method limit
        sb.append("  private static final class Names { static final String[] A = {\n")
        known.forEach { sb.append("    ").append(q(it.first)).append(",\n") }
        sb.append("  }; }\n\n")
        sb.append("  private static final class Classes { static final Class[] A = {\n")
        known.forEach { sb.append("    ").append(it.second).append(".class,\n") }
        sb.append("  }; }\n\n")
        sb.append("  private static final class Inst { static final Class[] A = {\n")
        instantiable.forEach { sb.append("    ").append(it).append(".class,\n") }
        sb.append("  }; }\n\n")
        sb.append("""
  private static java.util.HashMap<String, Class> byName;
  private static java.util.HashMap<Class, Integer> instIndex;

  private static void init() {
    if (byName != null) return;
    String[] names = Names.A;
    Class[] classes = Classes.A;
    byName = new java.util.HashMap<>(names.length * 2);
    for (int i = 0; i < names.length; i++) byName.put(names[i], classes[i]);
    Class[] inst = Inst.A;
    instIndex = new java.util.HashMap<>(inst.length * 2);
    for (int i = 0; i < inst.length; i++) instIndex.put(inst[i], i);
  }

  @Override
  public Class forName(String name) {
    init();
    return byName.get(name);
  }

  @Override
  public <T> T newInstance(Class<T> cls) {
    init();
    Integer i = instIndex.get(cls);
    return i == null ? null : (T) create(i);
  }

""")
        val chunk = 250
        val chunks = (instantiable.size + chunk - 1) / chunk
        sb.append("  private static Object create(int i) {\n    switch (i / $chunk) {\n")
        for (k in 0 until chunks) sb.append("      case $k: return create$k(i);\n")
        sb.append("      default: return null;\n    }\n  }\n\n")
        for (k in 0 until chunks) {
            sb.append("  private static Object create$k(int i) {\n    switch (i) {\n")
            for (i in k * chunk until minOf(instantiable.size, (k + 1) * chunk)) {
                sb.append("      case $i: return new ").append(instantiable[i]).append("();\n")
            }
            sb.append("      default: return null;\n    }\n  }\n\n")
        }
        sb.append("}\n")

        val f = out.get().file("com/shatteredpixel/shatteredpixeldungeon/web/WebReflection.java").asFile
        f.parentFile.mkdirs()
        f.writeText(sb.toString())
    }
}

sourceSets["main"].java.srcDir(generatedVersionDir)
sourceSets["main"].java.srcDir(generatedReflectionDir)
tasks.named("compileJava") { dependsOn(generateVersion, generateReflection) }

// ---------------------------------------------------------------------------------------------
gdxTeaVM {
    assets.from(project(":core").file("src/main/assets"))
    assets.from(project(":desktop").file("src/main/assets"))

    js {
        mainClass.set("com.shatteredpixel.shatteredpixeldungeon.web.WebLauncher")
        htmlTitle.set(appName)
        optimization.set(OptimizationLevel.BALANCED)
        obfuscated.set(true)
        // TeaVM compiles in a separate process; the whole game needs more than the 1 GB default
        outOfProcess.set(true)
        processMemory.set(6144)
    }
}

import groovy.json.JsonSlurper
import java.net.URI
import java.util.zip.ZipFile

plugins {
    `java-library`
    id("com.gradleup.shadow")
}

val paperApiVersion = (findProperty("paperApiVersion") as String?) ?: "1.21.4-R0.1-SNAPSHOT"

dependencies {
    implementation(project(":croppy-api"))
    implementation(project(":croppy-core"))
    implementation(project(":croppy-integrations:common"))
    implementation(project(":croppy-integrations:worldguard"))
    implementation(project(":croppy-integrations:papi"))
    implementation(project(":croppy-integrations:vault"))
    implementation(project(":croppy-integrations:decorate"))

    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    testImplementation("io.papermc.paper:paper-api:$paperApiVersion")
    testImplementation("net.kyori:adventure-text-serializer-plain:4.17.0")

    // PacketEvents network and protocol library (provided by server plugin)
    compileOnly("com.github.retrooper:packetevents-spigot:2.14.0")
    testImplementation("com.github.retrooper:packetevents-spigot:2.14.0")

    // Libby runtime library loader
    implementation("net.byteflux:libby-paper:1.3.2")

    // Incendo Cloud 2 Command Framework
    implementation("org.incendo:cloud-paper:2.0.1")
    implementation("org.incendo:cloud-annotations:2.1.0")

    // Compile-only database dependencies (loaded dynamically at runtime via Libby)
    compileOnly("com.zaxxer:HikariCP:7.1.0")
    compileOnly("org.xerial:sqlite-jdbc:3.49.1.0")

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    shadowJar {
        archiveBaseName.set("Croppy-paper")
        archiveClassifier.set("")
        relocate("org.incendo.cloud", "dev.darkblade.croppy.libs.cloud")
        relocate("io.leangen.geantyref", "dev.darkblade.croppy.libs.geantyref")
        relocate("net.byteflux.libby", "dev.darkblade.croppy.libs.libby")
    }
    jar {
        archiveClassifier.set("plain")
    }
    assemble {
        dependsOn(shadowJar)
    }
    build {
        dependsOn(shadowJar)
    }
}

val vanillaIconsVersion = "1.21.8"
val vanillaIconsOutputDir = layout.buildDirectory.dir("generated/resources/vanilla-icons")

val extractVanillaIcons = tasks.register("extractVanillaIcons") {
    group = "croppy"
    description = "Extracts vanilla Minecraft $vanillaIconsVersion item/block PNG icons from the cached Mojang client JAR."
    inputs.property("minecraftVersion", vanillaIconsVersion)
    outputs.dir(vanillaIconsOutputDir)

    doLast {
        val outRoot = vanillaIconsOutputDir.get().asFile.resolve("vanilla_icons")
        outRoot.mkdirs()

        val cacheDir = rootProject.file(".gradle/vanilla-cache")
        cacheDir.mkdirs()
        val clientJar = cacheDir.resolve("minecraft-$vanillaIconsVersion-client.jar")

        if (!clientJar.exists() || clientJar.length() == 0L) {
            try {
                logger.lifecycle("Downloading Minecraft $vanillaIconsVersion client JAR for vanilla preview icons...")
                val manifestUrl = URI("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").toURL()
                @Suppress("UNCHECKED_CAST")
                val manifest = JsonSlurper().parse(manifestUrl) as Map<String, Any>
                @Suppress("UNCHECKED_CAST")
                val versions = manifest["versions"] as List<Map<String, Any>>
                val versionEntry = versions.firstOrNull { it["id"] == vanillaIconsVersion }
                    ?: error("Minecraft version $vanillaIconsVersion not found in Piston Meta manifest")
                val versionUrl = URI(versionEntry["url"] as String).toURL()
                @Suppress("UNCHECKED_CAST")
                val versionMeta = JsonSlurper().parse(versionUrl) as Map<String, Any>
                @Suppress("UNCHECKED_CAST")
                val downloads = versionMeta["downloads"] as Map<String, Any>
                @Suppress("UNCHECKED_CAST")
                val clientDownload = downloads["client"] as Map<String, Any>
                val clientUrl = URI(clientDownload["url"] as String).toURL()
                val tmpJar = cacheDir.resolve("minecraft-$vanillaIconsVersion-client.jar.part")
                clientUrl.openStream().use { input ->
                    tmpJar.outputStream().use { output -> input.copyTo(output) }
                }
                if (clientJar.exists()) clientJar.delete()
                tmpJar.renameTo(clientJar)
            } catch (e: Exception) {
                logger.warn("Could not download Minecraft $vanillaIconsVersion client JAR (${e.message}); crafting previews will use fallback icons for vanilla materials.")
                return@doLast
            }
        }

        val prefixes = listOf(
            "assets/minecraft/textures/item/" to "item/",
            "assets/minecraft/textures/block/" to "block/"
        )
        var extracted = 0
        ZipFile(clientJar).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory || !entry.name.endsWith(".png")) continue
                for ((prefix, targetSubdir) in prefixes) {
                    if (entry.name.startsWith(prefix)) {
                        val rel = entry.name.removePrefix(prefix)
                        if (rel.contains('/')) continue // keep flat item/ and block/ icons
                        val dest = outRoot.resolve(targetSubdir + rel)
                        dest.parentFile.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                        extracted++
                        break
                    }
                }
            }
        }
        logger.lifecycle("Extracted $extracted vanilla $vanillaIconsVersion item/block icons into ${outRoot.relativeTo(projectDir)}")
    }
}

sourceSets.named("main") {
    resources.srcDir(extractVanillaIcons)
}

tasks.processResources {
    dependsOn(extractVanillaIcons)
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching(listOf("plugin.yml", "paper-plugin.yml")) {
        expand(props)
    }
}
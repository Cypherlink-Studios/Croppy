plugins {
    id("com.gradleup.shadow") version "8.3.7" apply false
}

val isJitPack = System.getenv("JITPACK")?.equals("true", ignoreCase = true) == true
val cliGroup = gradle.startParameter.projectProperties["group"]?.takeIf { it.isNotBlank() }
val cliVersion = gradle.startParameter.projectProperties["version"]?.takeIf { it.isNotBlank() }

allprojects {
    group = cliGroup
        ?: (if (isJitPack) System.getenv("GROUP")?.takeIf { it.isNotBlank() } else null)
        ?: "dev.darkblade.croppy"
    version = cliVersion
        ?: (if (isJitPack) System.getenv("VERSION")?.takeIf { it.isNotBlank() } else null)
        ?: "0.27.0"

    repositories {
        mavenLocal()
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://oss.sonatype.org/content/groups/public/")
        maven("https://repo.alessiodp.com/releases/")
        maven("https://repo.codemc.io/repository/maven-releases/")
        maven("https://maven.enginehub.org/repo/")
        maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
        maven("https://jitpack.io")
    }
}

subprojects {
    if (childProjects.isNotEmpty()) {
        return@subprojects
    }

    apply(plugin = "java-library")
    apply(plugin = "maven-publish")

    configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
        withSourcesJar()
        withJavadocJar()
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.release.set(21)
    }

    tasks.withType<Javadoc> {
        options.encoding = "UTF-8"
        (options as? StandardJavadocDocletOptions)?.addStringOption("Xdoclint:none", "-quiet")
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }

    val resolvedArtifactId = if (project.path.startsWith(":croppy-integrations:")) {
        "croppy-integrations-${project.name}"
    } else {
        project.name
    }

    configure<PublishingExtension> {
        publications {
            create<MavenPublication>("mavenJava") {
                from(components["java"])
                artifactId = resolvedArtifactId
                pom {
                    name.set(resolvedArtifactId)
                    description.set("Croppy modular agriculture, processing, and culinary engine ($resolvedArtifactId).")
                    url.set("https://github.com/Cypherlink-Studios/Croppy")
                    licenses {
                        license {
                            name.set("GNU General Public License v3.0 or later")
                            url.set("https://www.gnu.org/licenses/gpl-3.0.html")
                        }
                    }
                }
            }
        }
    }
}

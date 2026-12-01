plugins {
    `java-library`
}

val paperApiVersion = (findProperty("paperApiVersion") as String?) ?: "1.21.4-R0.1-SNAPSHOT"

dependencies {
    implementation(project(":croppy-api"))
    implementation(project(":croppy-integrations:common"))

    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    testImplementation("io.papermc.paper:paper-api:$paperApiVersion")

    compileOnly("com.github.DarkBladeDev:DecorAte:v0.6.0")
    testImplementation("com.github.DarkBladeDev:DecorAte:v0.6.0")

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

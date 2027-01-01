plugins {
    java
    id("org.teavm") version "0.17.1"
}

// Rules and scene are shared with the Android app; only Android-free packages are compiled here.
sourceSets.main {
    java.srcDir("../app/src/main/java")
    java.include("com/fantasy/snake/game/**", "com/fantasy/snake/scene/**", "com/fantasy/snake/web/**")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    compileOnly(teavm.libs.jsoApis)
}

teavm.js {
    mainClass = "com.fantasy.snake.web.WebMain"
    obfuscated = true
    targetFileName = "game.js"
}

// Android's strings.xml stays the only source of text; web-only texts are added in src/main/strings.
fun readStrings(vararg files: File): Map<String, String> {
    val texts = linkedMapOf<String, String>()
    for (file in files) {
        val nodes = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            .getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val node = nodes.item(i) as org.w3c.dom.Element
            texts[node.getAttribute("name")] = node.textContent
                .replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n")
        }
    }
    return texts
}

val res = file("../app/src/main/res")
val site = file("../Release/Web")

tasks.register<Sync>("site") {
    dependsOn("generateJavaScript")
    into(site)
    from("src/main/webapp")
    from(layout.buildDirectory.dir("generated/teavm/js")) { include("game.js") }
    from("../app/src/main/assets") { into("assets") }
    from(File(res, "raw")) { into("sound") }
    from(File(res, "drawable-nodpi")) { into("img") }
    doLast {
        val strings = mapOf(
            "en" to readStrings(File(res, "values/strings.xml"), file("src/main/strings/strings.xml")),
            "fa" to readStrings(File(res, "values-fa/strings.xml"), file("src/main/strings/strings-fa.xml")))
        val missing = strings.getValue("en").keys - strings.getValue("fa").keys
        require(missing.isEmpty()) { "Persian texts are missing: $missing" }
        File(site, "strings.json").writeText(groovy.json.JsonOutput.toJson(strings), Charsets.UTF_8)
        fun names(folder: File) = folder.list()!!.sorted()
        File(site, "assets.json").writeText(groovy.json.JsonOutput.toJson(mapOf(
            "shaders" to names(File(site, "assets/shaders")),
            "models" to names(File(site, "assets/models")),
            "sounds" to names(File(site, "sound")))), Charsets.UTF_8)
    }
}

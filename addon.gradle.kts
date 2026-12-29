tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("runClient")) {
        doFirst("configureFluxLoadingDefaults") {
            // Let FluxLoading own thumbnails and loading screens on a fresh dev client.
            val config = workingDir.resolve("config/etfuturum/mixins.cfg")
            if (!config.exists()) {
                config.parentFile.mkdirs()
                config.writeText(
                    """
                    "backported features" {
                        B:modernLoadingScreen=false
                        B:worldSaveThumbnails=false
                    }
                    """.trimIndent() + "\n"
                )
            }
        }
    }
    if (name.startsWith("runServer")) {
        doFirst("stripClientOnlyMods") {
            // Declared inside the action so the configuration cache can serialize it
            val clientOnlyModIds = listOf("angelica", "DistantHorizons", "ModularUI2", "clearmybackground", "fluxloading", "custom-main-menu", "euphoria-patches", "scrollingextras")
            classpath = classpath.filter { file ->
                clientOnlyModIds.none { file.name.contains(it, ignoreCase = true) }
            }
        }
    }
}

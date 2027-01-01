plugins {
    id("net.neoforged.moddev") version "2.0.150"
}

group = "com.mppl"
version = "1.2.1-fix1"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

sourceSets {
    main {
        // 数据生成输出目录（runData 生成），.cache 是 datagen 的哈希缓存，不进 jar
        resources.srcDir("src/generated/resources")
        resources.exclude(".cache/**")
    }
}

neoForge {
    version = "21.1.266"

    runs {
        create("client") {
            client()
        }
        create("server") {
            server()
        }
        create("data") {
            data()
            programArguments.addAll(
                "--mod", "mekanism_processing_line_extension", "--all",
                "--output", file("src/generated/resources").absolutePath,
                "--existing", file("src/main/resources").absolutePath
            )
        }
    }

    mods {
        create("mekanism_processing_line_extension") { sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    // 本地 mods 目录里的依赖，避免依赖 maven 上的 Mekanism（该仓库不可达）
    compileOnly(files("libs/Mekanism-1.21.1-10.7.19.85.jar"))
    compileOnly(files("libs/mekmm-1.21.1-1.4.2.jar"))
compileOnly(files("libs/MekanismElements-1.21.1-3.0.30-NeoForge.jar"))
    compileOnly(files("libs/jei-1.21.1-neoforge-19.70.0.469.jar"))
    compileOnly(files("libs/guideme-21.1.22.jar"))
    compileOnly(files("libs/mekenergistics-3.1.0.jar"))
    compileOnly(files("libs/MysticalAgriculture-1.21.1-8.0.30.jar"))
    // 数据生成（runData）需要这些模组在运行时可用
    runtimeOnly(files("libs/Mekanism-1.21.1-10.7.19.85.jar"))
    runtimeOnly(files("libs/mekmm-1.21.1-1.4.2.jar"))
    runtimeOnly(files("libs/evolvedmekanism-1.21.1-1.3.0-fix3.jar"))
    runtimeOnly(files("libs/igleelib.jar"))
    runtimeOnly(files("libs/mekanism_extras.jar"))
    runtimeOnly(files("libs/MekanismElements-1.21.1-3.0.30-NeoForge.jar"))
    runtimeOnly(files("libs/MekanismGenerators-1.21.1-10.7.19.85.jar"))
    runtimeOnly(files("libs/patchouli-1.21.1-93-NEOFORGE.jar"))
    runtimeOnly(files("libs/emextras.jar"))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

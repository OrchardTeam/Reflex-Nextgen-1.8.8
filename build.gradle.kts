plugins {
	id("java")
}

allprojects {
	apply(plugin = "eclipse")

	repositories {
		mavenCentral()
	}

	plugins.withId("java") {
		java {
			toolchain {
				languageVersion = JavaLanguageVersion.of(17)
			}
		}
	}
}

java {
	sourceCompatibility = JavaVersion.VERSION_11
	targetCompatibility = JavaVersion.VERSION_11
}

sourceSets {
	named("main") {
		java.srcDirs(
			"src/main/java",
			"src/game/java",
			"src/protocol-game/java",
			"src/protocol-relay/java",
			"src/platform-api/java",
			"replaymod/src/main/java",
			"replaymod/src/shim/java",
			"replaymod/src/platform-api/java",
			"replaymod/jGui/src/main/java",
			"replaymod/ReplayStudio/src/main/java",
			"litematica/src/main/java",
			"litematica/src/shim/java",
			"litematica/malilib/src/main/java",
			"perf/src/main/java",
			"emf/src/main/java",
			"etf/src/main/java"//here
		)
	}
}

dependencies {
	implementation(libs.bundles.common)
	compileOnly("org.projectlombok:lombok:1.18.34")
	annotationProcessor("org.projectlombok:lombok:1.18.34")
}

tasks.withType<Jar> {
	entryCompression = ZipEntryCompression.STORED
	// TeaVM will fail if anything from platform-api is in the JAR
	(fileTree("src/platform-api/java") + fileTree("replaymod/src/platform-api/java")).asFileTree.visit {
		if (!isDirectory) {
			if (path.endsWith(".java")) {
				exclude(path.substring(0, path.length - 5) + ".class")
			}
		}
	}
}

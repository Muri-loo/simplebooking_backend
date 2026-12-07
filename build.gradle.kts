plugins {
	alias(libs.plugins.kotlinJvm)
	alias(libs.plugins.kotlinSpring)
	alias(libs.plugins.kotlinKapt)
	alias(libs.plugins.springBoot)
	alias(libs.plugins.springDependencyManagement)
	alias(libs.plugins.detekt)
	alias(libs.plugins.jacoco)
}

group = "pt.simplebooking"
version = "0.0.1-SNAPSHOT"

base {
	archivesName.set("simplebooking-backend")
}

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(17)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation(libs.mapstruct)
	kapt(libs.mapstructProcessor)
	implementation(libs.firebaseAdmin)
	implementation(libs.kotlinReflect)
	implementation(libs.jacksonKotlin)
	implementation(libs.guava)
	implementation(libs.commonsCodec)
	implementation(libs.kotlinxCoroutinesCore)
	implementation(libs.springdoc.openapi.starter.webmvc.ui)
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-data-redis")
	implementation("org.springframework.boot:spring-boot-starter-cache")
	developmentOnly("org.springframework.boot:spring-boot-devtools")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
	testImplementation(libs.mockk)
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")

	constraints {
		implementation(libs.conscryptOpenjdkUber)
		testImplementation(libs.objenesis)
	}
}

kapt {
	correctErrorTypes = true
}

kotlin {
	compilerOptions {
		freeCompilerArgs.addAll("-Xjsr305=strict")
	}
}

tasks.withType<Test> {
	useJUnitPlatform()
	finalizedBy(tasks.jacocoTestReport)
}

jacoco {
	toolVersion = libs.versions.jacoco.get()
}

tasks.jacocoTestReport {
	dependsOn(tasks.test)

	reports {
		xml.required.set(true)
		html.required.set(true)
		csv.required.set(false)
	}
}
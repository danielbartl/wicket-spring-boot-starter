/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.jbaby.wicket.springboot;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The starter's {@code META-INF/spring-devtools.properties} moves Wicket into Spring Boot DevTools'
 * restart classloader. DevTools matches each {@code restart.include.*} pattern against the URL of
 * every classpath entry; a jar that references Wicket types but stays in the base classloader
 * breaks page deserialization, so every Wicket and wicketstuff jar, and the starter itself, must
 * match, and nothing else may.
 *
 * @author Daniel Bartl
 */
class DevToolsRestartIncludeTest {

	private static final String STARTER_JAR =
			"/repo/dev/jbaby/wicket-spring-boot-starter/0.1.0/wicket-spring-boot-starter-0.1.0.jar";

	@Test
	void givenTheJarsOnThisClasspath_whenDevToolsSortsThem_thenExactlyTheWicketJarsJoinTheRestartClassLoader()
			throws Exception {
		// given
		List<Pattern> restartIncludes = restartIncludePatterns();
		List<Path> jars = jarsOnTheClasspath();
		List<Path> wicketJars = jars.stream().filter(DevToolsRestartIncludeTest::isWicket).toList();

		// when
		List<Path> joining = jars.stream().filter(jar -> joinsTheRestartClassLoader(restartIncludes, jar)).toList();

		// then
		assertThat(wicketJars).as("Wicket jars on the test classpath").isNotEmpty();
		assertThat(joining).containsAll(wicketJars)
				.allMatch(jar -> isWicket(jar) || isWicketstuff(jar), "is a Wicket or wicketstuff jar");
	}

	@Test
	void givenTheStartersJar_whenDevToolsSortsIt_thenItJoinsTheRestartClassLoader() throws Exception {
		// given
		List<Pattern> restartIncludes = restartIncludePatterns();
		Path starter = Path.of(STARTER_JAR);

		// when
		boolean joins = joinsTheRestartClassLoader(restartIncludes, starter);

		// then
		assertThat(joins).isTrue();
	}

	private static List<Path> jarsOnTheClasspath() {
		return Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
				.map(Path::of)
				.filter(path -> path.getFileName().toString().endsWith(".jar"))
				.toList();
	}

	private static boolean isWicket(Path jar) {
		return jar.toString().contains("/org/apache/wicket/");
	}

	private static boolean isWicketstuff(Path jar) {
		return jar.toString().contains("/org/wicketstuff/");
	}

	private static List<Pattern> restartIncludePatterns() throws Exception {
		Properties properties = new Properties();
		try (InputStream in = DevToolsRestartIncludeTest.class
				.getResourceAsStream("/META-INF/spring-devtools.properties")) {
			assertThat(in).as("META-INF/spring-devtools.properties").isNotNull();
			properties.load(in);
		}
		return properties.stringPropertyNames().stream()
				.filter(name -> name.startsWith("restart.include."))
				.map(name -> Pattern.compile(properties.getProperty(name)))
				.toList();
	}

	private static boolean joinsTheRestartClassLoader(List<Pattern> restartIncludes, Path jar) {
		return restartIncludes.stream().anyMatch(pattern -> pattern.matcher(url(jar)).find());
	}

	private static String url(Path jar) {
		return jar.toUri().toString();
	}
}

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
package dev.jbaby.wicket.springboot.example;

import java.net.URI;
import java.net.URL;

import org.apache.wicket.Application;
import org.junit.jupiter.api.Test;
import org.springframework.boot.devtools.settings.DevToolsSettings;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shows how a library that references Wicket types but isn't named {@code wicket-*} joins
 * Wicket in Spring Boot DevTools' restart classloader.
 * <p>
 * The starter's {@code META-INF/spring-devtools.properties} covers {@code wicket-*} and
 * {@code wicketstuff-*} jars. A library such as Shadwick has to be added by a
 * {@code restart.include} entry of its own, in its jar or in the application's: DevTools reads
 * every {@code META-INF/spring-devtools.properties} on the classpath and adds up their patterns.
 * Left in the base classloader, such a library breaks restoring stored pages with a
 * {@code ClassCastException} on {@code @SpringBean} fields.
 * </p>
 * <p>
 * This module's test resources hold such an application file, with an entry for Shadwick.
 * </p>
 *
 * @author Daniel Bartl
 */
class DevToolsLibraryRestartIncludeTest {

	private final DevToolsSettings settings = DevToolsSettings.get();

	@Test
	void givenAWicketJar_whenDevToolsSortsIt_thenItJoinsTheRestartClassLoaderThroughTheStarter() throws Exception {
		// given
		URL wicketCore = Application.class.getProtectionDomain().getCodeSource().getLocation();

		// when
		boolean joins = settings.isRestartInclude(wicketCore);

		// then
		assertThat(joins).as(wicketCore.toString()).isTrue();
	}

	@Test
	void givenALibraryNotNamedWicket_whenDevToolsSortsIt_thenItJoinsThroughAnEntryOfItsOwn() throws Exception {
		// given: this module's spring-devtools.properties, with an entry for Shadwick
		URL shadwick = jar("dev/jbaby/shadwick/0.4.0/shadwick-0.4.0.jar");

		// when
		boolean joins = settings.isRestartInclude(shadwick);

		// then
		assertThat(joins).as(shadwick.toString()).isTrue();
	}

	@Test
	void givenAnotherLibrary_whenDevToolsSortsIt_thenItStaysInTheBaseClassLoader() throws Exception {
		// given
		URL spring = jar("org/springframework/spring-core/7.1.0/spring-core-7.1.0.jar");

		// when
		boolean joins = settings.isRestartInclude(spring);

		// then
		assertThat(joins).as(spring.toString()).isFalse();
	}

	private static URL jar(String path) throws Exception {
		return URI.create("file:/home/user/.m2/repository/" + path).toURL();
	}
}

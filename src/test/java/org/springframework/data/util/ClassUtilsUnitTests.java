/*
 * Copyright 2026-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.data.util;

import static org.assertj.core.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.data.classloadersupport.HidingClassLoader;

/**
 * Unit tests for {@link ClassUtils}.
 *
 * @author Christoph Strobl
 */
class ClassUtilsUnitTests {

	@Test
	void loadIfPresentReturnsClass() {
		assertThat(ClassUtils.loadIfPresent(Hidden.class.getName(), getClass().getClassLoader())).isEqualTo(Hidden.class);
	}

	@Test
	void loadIfPresentReturnsNullForAbsentClass() {
		assertThat(ClassUtils.loadIfPresent("com.acme.Absent", getClass().getClassLoader())).isNull();
	}

	@Test // GH-3575
	void loadIfPresentReturnsNullOnLinkageError() {

		ClassLoader classLoader = HidingClassLoader.hideTypes(Hidden.class)
				.failingWith(name -> new LinkageError("Not registered: " + name));

		assertThat(ClassUtils.loadIfPresent(Hidden.class.getName(), classLoader)).isNull();
	}

	@Test // GH-3575
	void loadIfPresentRethrowsReadabilityMismatch() {

		ClassLoader classLoader = HidingClassLoader.hideTypes(Hidden.class)
				.failingWith(name -> new IllegalAccessError("cannot read " + name));

		assertThatIllegalStateException() //
				.isThrownBy(() -> ClassUtils.loadIfPresent(Hidden.class.getName(), classLoader)) //
				.withMessageContaining("Readability mismatch");
	}

	@Test // GH-3575
	void ifPresentCallsActionForPresentClass() {

		List<Class<?>> loaded = new ArrayList<>();
		ClassUtils.ifPresent(Hidden.class.getName(), getClass().getClassLoader(), loaded::add);

		assertThat(loaded).containsExactly(Hidden.class);
	}

	@Test // GH-3575
	void ifPresentSkipsActionOnLinkageError() {

		ClassLoader classLoader = HidingClassLoader.hideTypes(Hidden.class)
				.failingWith(name -> new LinkageError("Not registered: " + name));

		List<Class<?>> loaded = new ArrayList<>();
		ClassUtils.ifPresent(Hidden.class.getName(), classLoader, loaded::add);

		assertThat(loaded).isEmpty();
	}

	static class Hidden {}
}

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
package org.springframework.data.repository.config;

import java.lang.annotation.Annotation;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.data.util.TypeCollector;

/**
 * Cache of types reachable from a root type or from a package scan, shared by the repositories of one AOT processing
 * run, so that a domain model reachable from many repositories is inspected once.
 *
 * @author Gabriel Hall
 * @since 4.3
 */
class ReachableTypes {

	private final Function<Collection<Class<?>>, List<Class<?>>> inspector;
	private final Map<Class<?>, List<Class<?>>> fromType = new ConcurrentHashMap<>();
	private final Map<ScanKey, List<Class<?>>> fromScan = new ConcurrentHashMap<>();

	ReachableTypes() {
		this(types -> TypeCollector.inspect(types).list());
	}

	ReachableTypes(Function<Collection<Class<?>>, List<Class<?>>> inspector) {
		this.inspector = inspector;
	}

	/**
	 * Return the types reachable from {@code type}, inspecting it on first use.
	 */
	List<Class<?>> from(Class<?> type) {
		return fromType.computeIfAbsent(type, it -> inspector.apply(Set.of(it)));
	}

	/**
	 * Return the types reachable from the types that a package scan finds, scanning and inspecting on first use.
	 */
	List<Class<?>> fromScan(Set<String> packages, Collection<Class<? extends Annotation>> annotations,
			Supplier<Set<Class<?>>> scan) {
		return fromScan.computeIfAbsent(new ScanKey(Set.copyOf(packages), Set.copyOf(annotations)),
				it -> inspector.apply(scan.get()));
	}

	private record ScanKey(Set<String> packages, Set<Class<? extends Annotation>> annotations) {
	}
}

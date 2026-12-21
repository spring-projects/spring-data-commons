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

import static org.assertj.core.api.Assertions.*;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ReachableTypes}.
 *
 * @author Gabriel Hall
 */
class ReachableTypesUnitTests {

	AtomicInteger inspections = new AtomicInteger();
	ReachableTypes reachableTypes = new ReachableTypes(types -> {
		inspections.incrementAndGet();
		return List.copyOf(types);
	});

	@Test // GH-4458
	void inspectsATypeOnceForAllRepositories() {

		List<Class<?>> first = reachableTypes.from(Order.class);
		List<Class<?>> second = reachableTypes.from(Order.class);

		assertThat(first).containsExactly(Order.class);
		assertThat(second).isSameAs(first);
		assertThat(inspections).hasValue(1);
	}

	@Test // GH-4458
	void inspectsEachTypeSeparately() {

		reachableTypes.from(Order.class);
		reachableTypes.from(Customer.class);

		assertThat(inspections).hasValue(2);
	}

	@Test // GH-4458
	void scansPackagesOnceForTheSamePackagesAndAnnotations() {

		AtomicInteger scans = new AtomicInteger();

		List<Class<?>> first = reachableTypes.fromScan(Set.of("example"), Set.of(Marker.class), () -> {
			scans.incrementAndGet();
			return Set.of(Order.class);
		});
		List<Class<?>> second = reachableTypes.fromScan(Set.of("example"), Set.of(Marker.class), () -> {
			scans.incrementAndGet();
			return Set.of(Order.class);
		});

		assertThat(first).containsExactly(Order.class);
		assertThat(second).isSameAs(first);
		assertThat(scans).hasValue(1);
		assertThat(inspections).hasValue(1);
	}

	@Retention(RetentionPolicy.RUNTIME)
	@interface Marker {
	}

	static class Customer {
	}

	static class Order {
		Customer customer;
	}
}

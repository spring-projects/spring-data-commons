/*
 * Copyright 2014-present the original author or authors.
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
import static org.mockito.Mockito.*;

import java.lang.annotation.Annotation;
import java.util.Collection;
import java.util.Collections;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.core.support.AbstractRepositoryMetadata;
import org.springframework.data.repository.core.support.RepositoryFactoryBeanSupport;
import org.springframework.data.repository.core.support.RepositoryFactorySupport;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.util.Streamable;

/**
 * Unit tests for {@link RepositoryConfigurationExtensionSupport}.
 *
 * @author Oliver Gierke
 * @author Aayush Garg
 */
class RepositoryConfigurationExtensionSupportUnitTests {

	RepositoryConfigurationExtensionSupport extension = new SampleRepositoryConfigurationExtension();

	@Test // DATACMNS-526
	void doesNotConsiderRepositoryForPlainTypeStrictMatch() {

		var metadata = AbstractRepositoryMetadata.getMetadata(PlainTypeRepository.class);
		assertThat(extension.isStrictRepositoryCandidate(metadata)).isFalse();
	}

	@Test // DATACMNS-526
	void considersRepositoryWithAnnotatedTypeStrictMatch() {

		var metadata = AbstractRepositoryMetadata.getMetadata(AnnotatedTypeRepository.class);
		assertThat(extension.isStrictRepositoryCandidate(metadata)).isTrue();
	}

	@Test // DATACMNS-526
	void considersRepositoryInterfaceExtendingStoreInterfaceStrictMatch() {

		var metadata = AbstractRepositoryMetadata.getMetadata(ExtendingInterface.class);
		assertThat(extension.isStrictRepositoryCandidate(metadata)).isTrue();
	}

	@Test // GH-3600
	void preservesRepositoryCandidateOrder() {

		var source = mock(RepositoryConfigurationSource.class);
		var loader = new DefaultResourceLoader();
		BeanDefinition plain = new RootBeanDefinition(PlainTypeRepository.class);
		BeanDefinition annotated = new RootBeanDefinition(AnnotatedTypeRepository.class);

		var extension = new SampleRepositoryConfigurationExtension() {

			@Override
			protected <T extends RepositoryConfigurationSource> RepositoryConfiguration<T> getRepositoryConfiguration(
					BeanDefinition candidate, T configSource) {

				// Use fixed hashes so iteration of an unordered set does not depend on object identity.
				return new DefaultRepositoryConfiguration<>(configSource, candidate, this) {

					@Override
					public int hashCode() {
						return candidate == plain ? 1 : 0;
					}
				};
			}
		};

		when(source.getCandidates(loader)).thenReturn(Streamable.of(plain, annotated));
		assertThat(extension.getRepositoryConfigurations(source, loader)) //
				.extracting(RepositoryConfiguration::getRepositoryInterface) //
				.containsExactly(PlainTypeRepository.class.getName(), AnnotatedTypeRepository.class.getName());

		when(source.getCandidates(loader)).thenReturn(Streamable.of(annotated, plain));
		assertThat(extension.getRepositoryConfigurations(source, loader)) //
				.extracting(RepositoryConfiguration::getRepositoryInterface) //
				.containsExactly(AnnotatedTypeRepository.class.getName(), PlainTypeRepository.class.getName());
	}

	@Test // DATACMNS-1174
	void rejectsReactiveRepositories() {

		AnnotationMetadata annotationMetadata = AnnotationMetadata.introspect(ReactiveConfiguration.class);
		Environment environment = new StandardEnvironment();
		ResourceLoader resourceLoader = new DefaultResourceLoader();
		var registry = mock(BeanDefinitionRegistry.class);

		RepositoryConfigurationSource source = new AnnotationRepositoryConfigurationSource(annotationMetadata,
				EnableRepositories.class, resourceLoader, environment, registry, null);

		assertThatThrownBy(() -> extension.getRepositoryConfigurations(source, resourceLoader))
				.isInstanceOf(InvalidDataAccessApiUsageException.class)
				.hasMessageContaining("Reactive Repositories are not supported");
	}

	@Test // DATACMNS-1596
	void doesNotClaimEntityIfNoIdentifyingAnnotationsAreExposed() {

		var extension = new NonIdentifyingConfigurationExtension();
		var metadata = AbstractRepositoryMetadata.getMetadata(AnnotatedTypeRepository.class);

		assertThat(extension.isStrictRepositoryCandidate(metadata)).isFalse();
	}

	static class SampleRepositoryConfigurationExtension extends RepositoryConfigurationExtensionSupport {

		@Override
		public String getModulePrefix() {
			return "core";
		}

		@Override
		public String getRepositoryFactoryBeanClassName() {
			return RepositoryFactorySupport.class.getName();
		}

		@Override
		public Collection<Class<? extends Annotation>> getIdentifyingAnnotations() {
			return Collections.singleton(Primary.class);
		}

		@Override
		protected Collection<Class<?>> getIdentifyingTypes() {
			return Collections.singleton(StoreInterface.class);
		}
	}

	static class NonIdentifyingConfigurationExtension extends RepositoryConfigurationExtensionSupport {

		@Override
		public String getModulePrefix() {
			return "non-identifying";
		}

		@Override
		public String getRepositoryFactoryBeanClassName() {
			return RepositoryFactoryBeanSupport.class.getName();
		}

		@Override
		protected Collection<Class<?>> getIdentifyingTypes() {
			return Collections.singleton(CrudRepository.class);
		}
	}

	@Primary
	static class AnnotatedType {}

	static class PlainType {}

	interface AnnotatedTypeRepository extends Repository<AnnotatedType, Long> {}

	interface PlainTypeRepository extends Repository<PlainType, Long> {}

	interface ReactiveRepository extends ReactiveCrudRepository<PlainType, Long> {}

	interface StoreInterface {}

	interface ExtendingInterface extends StoreInterface, Repository<PlainType, Long> {}

	@EnableRepositories
	static class SampleConfiguration {}

	@EnableRepositories(includeFilters = { @Filter(type = FilterType.ASSIGNABLE_TYPE, value = ReactiveRepository.class) },
			basePackageClasses = ReactiveRepository.class, considerNestedRepositories = true)
	class ReactiveConfiguration {}
}

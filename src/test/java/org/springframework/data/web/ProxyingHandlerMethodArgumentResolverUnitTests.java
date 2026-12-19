/*
 * Copyright 2017-present the original author or authors.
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
package org.springframework.data.web;

import static org.assertj.core.api.Assertions.*;

import example.ProjectedPayloadMarkedSampleInterface;
import example.SampleInterface;

import java.lang.reflect.Method;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.support.DefaultDataBinderFactory;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.multipart.MultipartFile;

/**
 * Unit tests for {@link ProxyingHandlerMethodArgumentResolver}.
 *
 * @author Oliver Gierke
 * @author Chris Bono
 * @author Mark Paluch
 * @author Sungjun Hwang
 * @soundtrack Karlijn Langendijk & Sönke Meinen - Englishman In New York (Sting,
 *             https://www.youtube.com/watch?v=O7LZsqrnaaA)
 */
class ProxyingHandlerMethodArgumentResolverUnitTests {

	ProxyingHandlerMethodArgumentResolver resolver = new ProxyingHandlerMethodArgumentResolver(
			() -> new DefaultConversionService(), true);

	@Test // DATACMNS-776
	void supportsAnnotatedInterfaceFromSpringNamespace() {

		var parameter = getParameter("withSpringAnnotatedInterface");

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void doesNotSupportUnannotatedInterfaceFromSpringNamespace() {

		var parameter = getParameter("withSpringUnannotatedInterface");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3301
	void supportsAnnotatedInterfaceFromUserPackage() {

		var parameter = getParameter("withUserAnnotatedInterface");

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // GH-3301
	void doesNotSupportUnannotatedInterfaceFromUserPackage() {

		var parameter = getParameter("withUserUnannotatedInterface");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // DATACMNS-776
	void doesNotSupportCoreJavaType() {

		var parameter = getParameter("with");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-2937
	void doesNotSupportForeignSpringAnnotations() {

		var parameter = getParameter("withForeignAnnotation");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3301
	void doesNotSupportAtModelAttribute() {

		var parameter = getParameter("withModelAttribute");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3258
	void doesNotSupportAtModelAttributeForMultipartParam() {

		var parameter = getParameter("withModelAttributeMultipart");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3258
	void supportsAtProjectedPayload() {

		var parameter = getParameter("withProjectedPayload");

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // GH-3258
	void doesNotSupportAtProjectedPayloadForMultipartParam() {

		var parameter = getParameter("withProjectedPayloadMultipart");

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-1136
	void bindsMultipartFilesAndFormParameters() throws Exception {

		var request = new MockMultipartHttpServletRequest();
		var file = new MockMultipartFile("file", "one.txt", "text/plain", new byte[] { 1 });
		var first = new MockMultipartFile("files", "two.txt", "text/plain", new byte[] { 2 });
		var second = new MockMultipartFile("files", "three.txt", "text/plain", new byte[] { 3 });
		request.addFile(file);
		request.addFile(first);
		request.addFile(second);
		request.addParameter("name", "example");

		var result = (MultipartProjection) resolver.resolveArgument(getParameter("withMultipartProjection"),
				new ModelAndViewContainer(), new ServletWebRequest(request), new DefaultDataBinderFactory(null));

		assertThat(result.getFile()).isSameAs(file);
		assertThat(result.getFiles()).containsExactly(first, second);
		assertThat(result.getName()).isEqualTo("example");
	}

	@Test // GH-1136
	void bindsOrdinaryFormParameters() throws Exception {

		var request = new MockHttpServletRequest();
		request.addParameter("name", "example");

		var result = (MultipartProjection) resolver.resolveArgument(getParameter("withMultipartProjection"),
				new ModelAndViewContainer(), new ServletWebRequest(request), new DefaultDataBinderFactory(null));

		assertThat(result.getName()).isEqualTo("example");
	}

	interface MultipartProjection {
		MultipartFile getFile();

		List<MultipartFile> getFiles();

		String getName();
	}

	private static MethodParameter getParameter(String methodName) {

		for (Method method : Controller.class.getMethods()) {

			if (method.getName().equals(methodName)) {
				return new MethodParameter(method, 0);
			}
		}

		throw new NoSuchMethodError(methodName);
	}

	@ProjectedPayload
	interface AnnotatedInterface {}

	interface UnannotatedInterface {}

	interface Controller {

		void withMultipartProjection(@ProjectedPayload MultipartProjection projection);

		void withSpringAnnotatedInterface(AnnotatedInterface param);

		void withSpringUnannotatedInterface(UnannotatedInterface param);

		void withUserAnnotatedInterface(ProjectedPayloadMarkedSampleInterface param);

		void withUserUnannotatedInterface(SampleInterface param);

		void with(List<Object> param);

		void withForeignAnnotation(@Autowired SampleInterface param);

		void withModelAttribute(@ModelAttribute SampleInterface param);

		void withModelAttributeMultipart(@ModelAttribute MultipartFile file);

		void withProjectedPayload(@ProjectedPayload SampleInterface param);

		void withProjectedPayloadMultipart(@ProjectedPayload MultipartFile file);
	}

}

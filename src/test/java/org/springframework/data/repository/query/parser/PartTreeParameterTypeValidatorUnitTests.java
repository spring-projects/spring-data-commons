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
package org.springframework.data.repository.query.parser;

import static org.assertj.core.api.Assertions.*;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.DefaultParameters;
import org.springframework.data.repository.query.Parameters;
import org.springframework.data.repository.query.ParametersSource;

/**
 * Unit tests for {@link PartTreeParameterTypeValidator}.
 *
 * @author Daksh Khungla
 */
class PartTreeParameterTypeValidatorUnitTests {

	@Test
	void rejectsParameterTypeThatCannotBeBoundToPropertyType() {

		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByFirstname", Float.class)) //
				.withMessageContaining("[firstname]") //
				.withMessageContaining("java.lang.Float") //
				.withMessageContaining("firstname") //
				.withMessageContaining("java.lang.String") //
				.withMessageContaining("findByFirstname");
	}

	@Test
	void rejectsStringParameterForNumericProperty() {

		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByAge", String.class)) //
				.withMessageContaining("java.lang.String") //
				.withMessageContaining("int");
	}

	@Test
	void rejectsNumericParameterForStringProperty() {
		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByFirstname", Integer.class));
	}

	@Test
	void rejectsParameterTypeMismatchOnAnyPartOfAConjunction() {

		assertThatIllegalArgumentException()
				.isThrownBy(() -> validate("findByFirstnameAndLastname", String.class, Double.class)) //
				.withMessageContaining("lastname") //
				.withMessageContaining("java.lang.Double");
	}

	@Test
	void rejectsParameterTypeMismatchForBetween() {

		assertThatIllegalArgumentException()
				.isThrownBy(() -> validate("findByAgeBetween", String.class, String.class)) //
				.withMessageContaining("age");
	}

	@Test
	void rejectsParameterTypeMismatchForComparisonOperator() {
		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByAgeLessThan", String.class));
	}

	@Test
	void rejectsParameterTypeMismatchForNestedProperty() {

		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByAddressCity", Integer.class)) //
				.withMessageContaining("address.city");
	}

	@Test
	void rejectsStringParameterForTemporalProperty() {

		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByBirthday", String.class)) //
				.withMessageContaining("java.time.LocalDate");
	}

	@Test
	void rejectsStringParameterForDateProperty() {
		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByCreatedBefore", String.class));
	}

	@Test
	void rejectsNumericParameterForBooleanProperty() {
		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByActive", int.class));
	}

	@Test
	void rejectsNumericParameterForEnumProperty() {
		assertThatIllegalArgumentException().isThrownBy(() -> validate("findByStatus", Integer.class));
	}

	@Test
	void acceptsMatchingTypes() {

		assertThatNoException().isThrownBy(() -> validate("findByFirstname", String.class));
		assertThatNoException().isThrownBy(() -> validate("findByAge", int.class));
		assertThatNoException().isThrownBy(() -> validate("findByStatus", Status.class));
		assertThatNoException().isThrownBy(() -> validate("findByBirthday", LocalDate.class));
		assertThatNoException().isThrownBy(() -> validate("findByExternalId", UUID.class));
	}

	@Test
	void acceptsPrimitiveAndWrapperCombinations() {

		assertThatNoException().isThrownBy(() -> validate("findByAge", Integer.class));
		assertThatNoException().isThrownBy(() -> validate("findByRank", int.class));
		assertThatNoException().isThrownBy(() -> validate("findByActive", boolean.class));
		assertThatNoException().isThrownBy(() -> validate("findByActive", Boolean.class));
	}

	@Test
	void acceptsNumericWideningAndNarrowing() {

		assertThatNoException().isThrownBy(() -> validate("findById", Integer.class));
		assertThatNoException().isThrownBy(() -> validate("findByRank", long.class));
		assertThatNoException().isThrownBy(() -> validate("findBySalary", Double.class));
	}

	@Test
	void acceptsObjectParameter() {
		assertThatNoException().isThrownBy(() -> validate("findByFirstname", Object.class));
	}

	@Test
	void acceptsOptionalParameter() {
		assertThatNoException().isThrownBy(() -> validate("findByFirstname", Optional.class));
	}

	@Test
	void acceptsEnumAndStringCombinations() {

		assertThatNoException().isThrownBy(() -> validate("findByStatus", String.class));
		assertThatNoException().isThrownBy(() -> validate("findByFirstname", Status.class));
	}

	@Test
	void acceptsStringForTypesConvertibleFromString() {

		assertThatNoException().isThrownBy(() -> validate("findByExternalId", String.class));
		assertThatNoException().isThrownBy(() -> validate("findByActive", String.class));
		assertThatNoException().isThrownBy(() -> validate("findByInitial", String.class));
	}

	@Test
	void acceptsDateAndTimeTypes() {

		assertThatNoException().isThrownBy(() -> validate("findByBirthday", LocalDate.class));
		assertThatNoException().isThrownBy(() -> validate("findByBirthday", Instant.class));
		assertThatNoException().isThrownBy(() -> validate("findByCreated", Date.class));
	}

	@Test
	void acceptsCollectionElementTypes() {

		assertThatNoException().isThrownBy(() -> validate("findByTags", String.class));
		assertThatNoException().isThrownBy(() -> validate("findByNumbers", Integer.class));
	}

	@Test
	void ignoresCollectionProperties() {
		assertThatNoException().isThrownBy(() -> validate("findByTags", Integer.class));
	}

	@Test
	void ignoresCollectionAndArrayParameters() {

		assertThatNoException().isThrownBy(() -> validate("findByTags", Collection.class));
		assertThatNoException().isThrownBy(() -> validate("findByLocation", double[].class));
	}

	@Test
	void ignoresCustomPropertyTypes() {

		assertThatNoException().isThrownBy(() -> validate("findByMoney", String.class));
		assertThatNoException().isThrownBy(() -> validate("findByPayload", String.class));
	}

	@Test
	void skipsStringOperators() {
		assertThatNoException().isThrownBy(() -> validate("findByFirstnameContaining", String.class));
	}

	@Test
	void skipsInOperator() {

		assertThatNoException().isThrownBy(() -> validate("findByAgeIn", Collection.class));
		assertThatNoException().isThrownBy(() -> validate("findByStatusIn", Collection.class));
	}

	@Test
	void ignoresArgumentsLessOperators() {

		assertThatNoException().isThrownBy(() -> validate("findByFirstnameIsNull"));
		assertThatNoException().isThrownBy(() -> validate("findByActiveTrue"));
	}

	@Test
	void ignoresMissingParameters() {
		assertThatNoException().isThrownBy(() -> validate("findByFirstnameAndLastname", String.class));
	}

	@Test
	void ignoresAdditionalParameters() {
		assertThatNoException().isThrownBy(() -> validate("findByFirstname", String.class, String.class));
	}

	@Test
	void ignoresSpecialParameters() {

		assertThatNoException()
				.isThrownBy(() -> validate("findByFirstnameAndLastname", String.class, String.class, Pageable.class));
		assertThatNoException()
				.isThrownBy(() -> validate("findByFirstnameAndLastname", Pageable.class, String.class, String.class));
	}

	@Test
	void rejectsNullArguments() {

		PartTree tree = new PartTree("findByFirstname", Person.class);

		assertThatIllegalArgumentException().isThrownBy(
				() -> PartTreeParameterTypeValidator.validate(null, method("findByFirstname", String.class)));
		assertThatIllegalArgumentException()
				.isThrownBy(() -> PartTreeParameterTypeValidator.validate(tree, (Method) null));
		assertThatIllegalArgumentException()
				.isThrownBy(() -> PartTreeParameterTypeValidator.validate(tree, (Parameters<?, ?>) null));
	}

	@Test
	void validatesParameters() {

		Method method = method("findByFirstname", Float.class);
		Parameters<?, ?> parameters = new DefaultParameters(ParametersSource.of(method));

		assertThatIllegalArgumentException()
				.isThrownBy(() -> PartTreeParameterTypeValidator.validate(new PartTree("findByFirstname", Person.class),
						parameters));
	}

	@Test
	void acceptsParametersWithMatchingTypes() {

		Method method = method("findByFirstname", String.class);
		Parameters<?, ?> parameters = new DefaultParameters(ParametersSource.of(method));

		assertThatNoException().isThrownBy(
				() -> PartTreeParameterTypeValidator.validate(new PartTree("findByFirstname", Person.class), parameters));
	}

	private static void validate(String methodName, Class<?>... parameterTypes) {
		PartTreeParameterTypeValidator.validate(new PartTree(methodName, Person.class),
				method(methodName, parameterTypes));
	}

	private static Method method(String name, Class<?>... parameterTypes) {

		try {
			return Sample.class.getDeclaredMethod(name, parameterTypes);
		} catch (NoSuchMethodException o_O) {
			throw new IllegalStateException(String.format("No method %s on %s", name, Sample.class), o_O);
		}
	}

	interface Sample {

		void findByFirstname(String firstname);

		void findByFirstname(Float firstname);

		void findByFirstname(Integer firstname);

		void findByFirstname(Object firstname);

		void findByFirstname(Optional<String> firstname);

		void findByFirstname(String firstname, String extra);

		void findByFirstnameAndLastname(String firstname, String lastname);

		void findByFirstnameAndLastname(String firstname, Double lastname);

		void findByFirstnameAndLastname(String firstname);

		void findByFirstnameAndLastname(String firstname, String lastname, Pageable pageable);

		void findByFirstnameAndLastname(Pageable pageable, String firstname, String lastname);

		void findByFirstnameContaining(String firstname);

		void findByFirstnameIsNull();

		void findByAge(int age);

		void findByAge(Integer age);

		void findByAge(String age);

		void findByAgeBetween(int from, int to);

		void findByAgeBetween(String from, String to);

		void findByAgeLessThan(String age);

		void findByAgeGreaterThan(Integer age);

		void findByAgeIn(Collection<Integer> ages);

		void findByRank(int rank);

		void findByRank(long rank);

		void findById(Integer id);

		void findBySalary(Double salary);

		void findByActive(boolean active);

		void findByActive(Boolean active);

		void findByActive(int active);

		void findByActive(String active);

		void findByActiveTrue();

		void findByInitial(String initial);

		void findByStatus(Status status);

		void findByStatus(String status);

		void findByStatus(Integer status);

		void findByStatusIn(Collection<Status> statuses);

		void findByFirstname(Status firstname);

		void findByBirthday(LocalDate birthday);

		void findByBirthday(Instant birthday);

		void findByBirthday(String birthday);

		void findByCreated(Date created);

		void findByCreatedBefore(String created);

		void findByExternalId(String externalId);

		void findByExternalId(UUID externalId);

		void findByAddressCity(String city);

		void findByAddressCity(Integer city);

		void findByTags(String tag);

		void findByTags(Integer tag);

		void findByTags(Collection<String> tags);

		void findByNumbers(Integer number);

		void findByLocation(double[] location);

		void findByMoney(String amount);

		void findByPayload(String payload);
	}

	enum Status {
		ACTIVE, INACTIVE
	}

	static class Person {

		String firstname;
		String lastname;
		int age;
		Integer rank;
		long id;
		BigDecimal salary;
		boolean active;
		char initial;
		UUID externalId;
		Status status;
		LocalDate birthday;
		Date created;
		List<String> tags;
		Set<Integer> numbers;
		double[] location;
		Address address;
		Money money;
		Object payload;
	}

	static class Address {
		String city;
		Integer zip;
	}

	static class Money {
		String amount;
	}
}

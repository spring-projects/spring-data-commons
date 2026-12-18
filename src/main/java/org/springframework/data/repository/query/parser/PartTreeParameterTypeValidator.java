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

import java.lang.reflect.Method;
import java.time.temporal.Temporal;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalAmount;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.springframework.data.core.PropertyPath;
import org.springframework.data.repository.query.DefaultParameters;
import org.springframework.data.repository.query.Parameter;
import org.springframework.data.repository.query.Parameters;
import org.springframework.data.repository.query.ParametersSource;
import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;

/**
 * Validates that the bindable parameters of a derived query method can be bound to the properties they are compared
 * against.
 * <p>
 * A {@link PartTree} only verifies that the properties referenced in a method name exist on the domain type. A method
 * like {@code findByFirstname(Float firstname)} on a {@link String} {@code firstname} property therefore bootstraps
 * without complaint and only fails when the query is executed. Store modules that create a {@link PartTree} based query
 * can invoke this validator to detect such a mismatch when the query method is set up.
 * <p>
 * The validation is deliberately conservative as it must not reject queries that work today:
 * <ul>
 * <li>Parameter and property type are considered compatible if they are assignable to each other, if both are numbers,
 * both are strings, both are date/time types, or if one is a string and the other an enum, {@link UUID},
 * {@link Boolean} or {@link Character}.</li>
 * <li>Types the framework has no knowledge about, {@link Object} parameters, collection, array and map parameters as
 * well as collection typed properties are not checked as stores may convert them using a custom
 * {@code Converter}.</li>
 * <li>Only operators that compare the property against a value are checked. String operators ({@code LIKE},
 * {@code CONTAINING}, {@code STARTING_WITH}, ...), {@code IN} (the parameter only carries the element type
 * generically), geo operators and operators without arguments are skipped.</li>
 * <li>The number of parameters is not validated, that is left to the store module that already fails on an argument
 * count mismatch. Validation stops as soon as a part cannot be matched to a parameter.</li>
 * </ul>
 *
 * @author Daksh Khungla
 * @since 4.3
 */
public final class PartTreeParameterTypeValidator {

	private PartTreeParameterTypeValidator() {}

	/**
	 * Validates that the bindable parameters of the given {@link Method} can be bound to the properties of the given
	 * {@link PartTree}.
	 *
	 * @param tree must not be {@literal null}.
	 * @param method must not be {@literal null}.
	 * @throws IllegalArgumentException if a bindable parameter cannot be assigned or converted to the type of the
	 *           property it is compared against.
	 */
	public static void validate(PartTree tree, Method method) {

		Assert.notNull(method, "Method must not be null");

		validate(tree, new DefaultParameters(ParametersSource.of(method)), method.getName());
	}

	/**
	 * Validates that the bindable {@link Parameters} can be bound to the properties of the given {@link PartTree}.
	 *
	 * @param tree must not be {@literal null}.
	 * @param parameters must not be {@literal null}.
	 * @throws IllegalArgumentException if a bindable parameter cannot be assigned or converted to the type of the
	 *           property it is compared against.
	 */
	public static void validate(PartTree tree, Parameters<?, ?> parameters) {
		validate(tree, parameters, null);
	}

	private static void validate(PartTree tree, Parameters<?, ?> parameters, @Nullable String methodName) {

		Assert.notNull(tree, "PartTree must not be null");
		Assert.notNull(parameters, "Parameters must not be null");

		Iterator<? extends Parameter> bindableParameters = parameters.getBindableParameters().iterator();

		for (Part part : tree.getParts()) {

			for (int i = 0; i < part.getNumberOfArguments(); i++) {

				if (!bindableParameters.hasNext()) {
					return;
				}

				Parameter parameter = bindableParameters.next();

				if (comparesValue(part.getType())) {
					verifyTypeCompatibility(part, parameter, methodName);
				}
			}
		}
	}

	/**
	 * Returns whether the given {@link Part.Type} compares the property against a value, which is the case for all
	 * operators except the string, {@code IN}, geo and argument-less operators.
	 */
	private static boolean comparesValue(Part.Type type) {

		return switch (type) {
			case SIMPLE_PROPERTY, NEGATING_SIMPLE_PROPERTY, LESS_THAN, LESS_THAN_EQUAL, GREATER_THAN,
					GREATER_THAN_EQUAL, BEFORE, AFTER, BETWEEN -> true;
			default -> false;
		};
	}

	private static void verifyTypeCompatibility(Part part, Parameter parameter, @Nullable String methodName) {

		PropertyPath property = part.getProperty();
		Class<?> parameterType = ClassUtils.resolvePrimitiveIfNecessary(parameter.getType());
		Class<?> propertyType = resolvePropertyType(property);

		if (propertyType == null || !isKnownType(parameterType) || !isKnownType(propertyType)) {
			return;
		}

		if (isCompatible(parameterType, propertyType)) {
			return;
		}

		throw new IllegalArgumentException(String.format(
				"Cannot bind parameter %s of type %s to property %s of type %s%s; the parameter type has to be "
						+ "assignable to the property type or convertible into it",
				describe(parameter), parameterType.getName(), property.toDotPath(), propertyType.getName(),
				methodName == null ? "" : " in query method " + methodName));
	}

	private static String describe(Parameter parameter) {
		return parameter.getName().map(name -> "[" + name + "]").orElse("[" + parameter.getIndex() + "]");
	}

	/**
	 * Returns the type of the leaf property or {@literal null} if it is a collection or cannot be resolved, in which case
	 * the property is not validated.
	 */
	private static @Nullable Class<?> resolvePropertyType(PropertyPath property) {

		try {

			PropertyPath leaf = property.getLeafProperty();

			if (leaf.getTypeInformation().isCollectionLike()) {
				return null;
			}

			return ClassUtils.resolvePrimitiveIfNecessary(leaf.getType());
		} catch (RuntimeException o_O) {
			// Unresolvable property type, for example a generic type variable. Leave it to the store module to fail.
			return null;
		}
	}

	/**
	 * Returns whether the given type is a type the framework knows how to convert. Anything else, custom domain types in
	 * particular, is not validated as stores may register a custom {@code Converter} for it.
	 */
	private static boolean isKnownType(Class<?> type) {
		return isString(type) || isNumber(type) || isTemporal(type) || isBoolean(type) || isCharacter(type)
				|| type.isEnum() || UUID.class.equals(type);
	}

	private static boolean isCompatible(Class<?> parameterType, Class<?> propertyType) {

		if (propertyType.isAssignableFrom(parameterType) || parameterType.isAssignableFrom(propertyType)) {
			return true;
		}

		if (isNumber(parameterType) && isNumber(propertyType)) {
			return true;
		}

		if (isString(parameterType) && isString(propertyType)) {
			return true;
		}

		if (isTemporal(parameterType) && isTemporal(propertyType)) {
			return true;
		}

		if (isString(parameterType) && isStringConvertible(propertyType)) {
			return true;
		}

		return isString(propertyType) && isStringConvertible(parameterType);
	}

	/**
	 * Returns whether the given type can be converted from and into a {@link String}, which is what stores do for enums,
	 * {@link UUID}s, {@link Boolean}s and {@link Character}s.
	 */
	private static boolean isStringConvertible(Class<?> type) {
		return type.isEnum() || UUID.class.equals(type) || isBoolean(type) || isCharacter(type);
	}

	private static boolean isString(Class<?> type) {
		return CharSequence.class.isAssignableFrom(type);
	}

	private static boolean isNumber(Class<?> type) {
		return Number.class.isAssignableFrom(type);
	}

	private static boolean isBoolean(Class<?> type) {
		return Boolean.class.equals(type);
	}

	private static boolean isCharacter(Class<?> type) {
		return Character.class.equals(type);
	}

	private static boolean isTemporal(Class<?> type) {
		return Date.class.isAssignableFrom(type) || Calendar.class.isAssignableFrom(type)
				|| Temporal.class.isAssignableFrom(type) || TemporalAccessor.class.isAssignableFrom(type)
				|| TemporalAmount.class.isAssignableFrom(type);
	}
}

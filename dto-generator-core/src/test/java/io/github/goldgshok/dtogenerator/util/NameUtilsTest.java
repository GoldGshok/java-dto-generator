package io.github.goldgshok.dtogenerator.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NameUtilsTest {

    @Test
    void toCamelCase_shouldConvertSnakeToCamel() {
        assertEquals("firstName", NameUtils.toCamelCase("first_name"));
        assertEquals("userId", NameUtils.toCamelCase("user_id"));
    }

    @Test
    void toCamelCase_shouldHandleSingleWord() {
        assertEquals("username", NameUtils.toCamelCase("username"));
    }

    @Test
    void toCamelCase_alreadyCamelCase() {
        assertEquals("userName", NameUtils.toCamelCase("userName"));
    }

    @Test
    void toCamelCase_shouldHandleMultipleUnderscores() {
        assertEquals("userAccountId", NameUtils.toCamelCase("user_account_id"));
        assertEquals("userId", NameUtils.toCamelCase("user__id"));
    }

    @Test
    void toCamelCase_shouldHandleUpperCaseInput() {
        assertEquals("USERID", NameUtils.toCamelCase("USER_ID"));
    }

    @Test
    void toCamelCase_shouldHandleEmptyString() {
        assertEquals("", NameUtils.toCamelCase(""));
    }

    @Test
    void capitalize_shouldCapitalizeFirstLetter() {
        assertEquals("Hello", NameUtils.capitalize("hello"));
        assertEquals("Hello", NameUtils.capitalize("Hello"));
    }

    @Test
    void capitalize_shouldHandleEmptyOrNull() {
        assertNull(NameUtils.capitalize(null));
        assertEquals("", NameUtils.capitalize(""));
    }

    @Test
    void capitalize_shouldHandleSingleChar() {
        assertEquals("A", NameUtils.capitalize("a"));
        assertEquals("Z", NameUtils.capitalize("z"));
    }

    @Test
    void getClassName_shouldExtractSimpleClass() {
        assertEquals("String", NameUtils.getClassName("java.lang.String"));
        assertEquals("MyClass", NameUtils.getClassName("com.example.MyClass"));
    }

    @Test
    void getClassName_shouldHandleNoPackage() {
        assertEquals("MyClass", NameUtils.getClassName("MyClass"));
    }

    @Test
    void getClassName_shouldHandleInnerClass() {
        assertEquals("Outer$Inner", NameUtils.getClassName("com.example.Outer$Inner"));
    }

    @Test
    void getClassName_shouldHandleSingleSegment() {
        assertEquals("", NameUtils.getClassName("example."));
        assertEquals("", NameUtils.getClassName("."));
    }

    @Test
    void getClassName_shouldHandleEmptyString() {
        assertEquals("", NameUtils.getClassName(""));
    }
}
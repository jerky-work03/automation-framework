package com.automation.utils;

import java.util.Locale;
import java.util.UUID;

import net.datafaker.Faker;

/**
 * Random test data so parallel tests never collide on the same user/email.
 * One Faker per thread (Faker is not guaranteed thread-safe).
 */
public final class FakerUtils {

    private static final ThreadLocal<Faker> FAKER = ThreadLocal.withInitial(() -> new Faker(Locale.ENGLISH));

    private FakerUtils() {
    }

    public static Faker faker() {
        return FAKER.get();
    }

    public static String firstName() {
        return faker().name().firstName();
    }

    public static String lastName() {
        return faker().name().lastName();
    }

    public static String fullName() {
        return faker().name().fullName();
    }

    /** Unique email on a reserved test domain (RFC 2606) — never sends real mail. */
    public static String uniqueEmail() {
        return "qa+" + shortId() + "@example.com";
    }

    public static String username() {
        return "qa_" + shortId();
    }

    /** Password with upper, lower, digit and symbol — satisfies most password policies. */
    public static String strongPassword() {
        return "Qa" + faker().number().digits(4) + "!" + faker().letterify("????").toLowerCase(Locale.ROOT);
    }

    public static String phoneNumber() {
        return faker().phoneNumber().cellPhone();
    }

    public static String postalCode() {
        return faker().address().zipCode();
    }

    public static String streetAddress() {
        return faker().address().streetAddress();
    }

    public static String sentence() {
        return faker().lorem().sentence();
    }

    public static int numberBetween(int minInclusive, int maxExclusive) {
        return faker().number().numberBetween(minInclusive, maxExclusive);
    }

    /** 8-char random id, e.g. for unique names. */
    public static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

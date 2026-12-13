package com.automation.core.listeners;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import org.testng.IAnnotationTransformer;
import org.testng.annotations.ITestAnnotation;

/** Applies {@link RetryAnalyzer} to every {@code @Test} that does not declare its own analyzer. */
public class RetryTransformer implements IAnnotationTransformer {

    @Override
    @SuppressWarnings("rawtypes")
    public void transform(ITestAnnotation annotation, Class testClass, Constructor testConstructor,
                          Method testMethod) {
        Class<?> current = annotation.getRetryAnalyzerClass();
        if (current == null || current.getName().startsWith("org.testng.")) {
            annotation.setRetryAnalyzer(RetryAnalyzer.class);
        }
    }
}

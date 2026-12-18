package com.automation.core.listeners;

import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.IAlterSuiteListener;
import org.testng.xml.XmlSuite;

import com.automation.core.config.ConfigKeys;
import com.automation.core.config.ConfigManager;

/**
 * Lowers the number of tests run in parallel when {@code test.threads} is set: in a site file for a site whose
 * backend cannot take the suite's default load, or with {@code -Dtest.threads} for a slow runner. Only ever
 * lowers the suite's own thread counts; a suite that runs one test at a time is left alone.
 */
public class ThreadCountListener implements IAlterSuiteListener {

    private static final Logger LOG = LogManager.getLogger(ThreadCountListener.class);

    @Override
    public void alter(List<XmlSuite> suites) {
        int threads = ConfigManager.getInstance().getInt(ConfigKeys.TEST_THREADS, 0);
        if (threads <= 0) {
            return;
        }
        for (XmlSuite suite : suites) {
            if (threads < suite.getThreadCount()) {
                suite.setThreadCount(threads);
            }
            if (threads < suite.getDataProviderThreadCount()) {
                suite.setDataProviderThreadCount(threads);
            }
            suite.getTests().stream().filter(t -> t.getThreadCount() > threads).forEach(t -> t.setThreadCount(threads));
            LOG.info("Suite '{}': at most {} test(s) in parallel (test.threads)", suite.getName(), threads);
        }
    }
}

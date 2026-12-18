package com.automation.runnerui;

import java.util.ArrayList;
import java.util.List;

/** Maven arguments for the two jobs the dashboard runs: the tests, then the Allure HTML report. */
public final class MavenArgs {

    private MavenArgs() {
    }

    public static List<String> testRun(RunRequest request) {
        List<String> args = new ArrayList<>(List.of("-B", "clean", "test",
                "-Dsuite=" + request.suite(),
                "-Dsite=" + request.site(),
                "-Denv=" + request.env(),
                "-Dheadless=" + request.headless()));
        if (!request.isCrossBrowser()) {
            args.add("-Dbrowser=" + request.browser());
        }
        if (!request.device().isEmpty()) {
            args.add("-Ddevice=" + request.device());
        }
        if (request.grid()) {
            args.add("-Dremote=true");
            args.add("-Dgrid.url=" + request.gridUrl());
        }
        if (!request.genericUrlList().isEmpty()) {
            args.add("-Dgeneric.urls=" + String.join(",", request.genericUrlList()));
        }
        return args;
    }

    public static List<String> allureReport() {
        return List.of("-B", "-q", "allure:report");
    }
}

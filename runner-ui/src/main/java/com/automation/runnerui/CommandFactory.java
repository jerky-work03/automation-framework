package com.automation.runnerui;

import java.util.List;

/** Turns Maven arguments into the full command line of a process. Tests plug in a fake Maven here. */
@FunctionalInterface
public interface CommandFactory {

    List<String> command(List<String> mavenArgs);
}

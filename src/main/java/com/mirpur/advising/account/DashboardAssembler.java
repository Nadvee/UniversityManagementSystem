package com.mirpur.advising.account;

import java.util.Map;

public interface DashboardAssembler {
    String role();
    Map<String, Object> assemble(Map<String, Object> user);
}

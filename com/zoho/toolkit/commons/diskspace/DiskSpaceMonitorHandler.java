package com.zoho.toolkit.commons.diskspace;

@FunctionalInterface
public interface DiskSpaceMonitorHandler {
   void monitoredDiskUsage(StatusMessage var1, DiskSpaceMonitor var2);
}

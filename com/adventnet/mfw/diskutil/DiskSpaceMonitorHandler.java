package com.adventnet.mfw.diskutil;

public interface DiskSpaceMonitorHandler {
   void monitoredDiskUsage(DiskSpaceStatus var1);

   DiskSpaceMonitorConstants.DISKSPACE_STATUS preInvokeServerShutDown();
}

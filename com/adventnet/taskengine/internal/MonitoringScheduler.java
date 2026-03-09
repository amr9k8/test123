package com.adventnet.taskengine.internal;

import com.adventnet.taskengine.TaskContext;

public interface MonitoringScheduler {
   void initializeInstrumentation(TaskContext var1);

   void finishInstrumentation(int var1, Throwable var2);
}

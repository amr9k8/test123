package com.adventnet.taskengine;

public interface ScheduleRetryHandler {
   long getNextScheduleTime(TaskContext var1, long var2);
}

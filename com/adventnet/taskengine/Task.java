package com.adventnet.taskengine;

public interface Task {
   String DEFAULT_NORMAL_POOL = "default";
   String ASYNCH_POOL = "asynchThreadPool";
   int NOT_STARTED = -1;
   int CONTINUE = 0;
   int STARTED = 1;
   int DEFER = 2;
   int COMPLETED = 3;

   void executeTask(TaskContext var1) throws TaskExecutionException;

   void stopTask() throws TaskExecutionException;

   default int remindTask(TaskContext taskContext) throws TaskExecutionException {
      return 0;
   }
}

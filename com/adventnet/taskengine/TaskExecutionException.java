package com.adventnet.taskengine;

public class TaskExecutionException extends Exception {
   public TaskExecutionException() {
   }

   public TaskExecutionException(String msg) {
      super(msg);
   }

   public TaskExecutionException(String msg, Throwable thr) {
      super(msg, thr);
   }

   public TaskExecutionException(Throwable msg) {
      super(msg);
   }
}

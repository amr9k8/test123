package com.adventnet.taskengine;

public interface TaskCompletionHandler {
   void onSuccess(TaskContext var1) throws Exception;

   void onFailure(TaskContext var1) throws Exception;
}

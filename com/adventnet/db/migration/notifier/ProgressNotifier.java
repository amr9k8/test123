package com.adventnet.db.migration.notifier;

import java.util.List;

public interface ProgressNotifier {
   void initialize(List<String> var1, int var2);

   void migrationStarted();

   void startedProcessingTable(String var1);

   void startedLevel1(String var1);

   void startedLevel2(String var1);

   @Deprecated
   void completedPercentageOfLevel1(String var1, int var2);

   @Deprecated
   void completedPercentageOfLevel2(String var1, int var2);

   void migratedRows(String var1, long var2, long var4);

   void completedLevel1(String var1);

   void completedLevel2(String var1);

   void completedProcessingTable(String var1);

   @Deprecated
   void isFailed(String var1);

   void migrationStopped();

   void startedLevel1Process();

   void startedLevel2Process();

   void completedLevel1Process();

   void completedLevel2Process();

   void printMessage(String var1);
}

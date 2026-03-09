package com.adventnet.db.schema.analyze.notifier;

import java.util.List;

public interface SchemaAnalyzerProgressNotifier {
   void initialize(int var1, List<String> var2);

   void updateProgress(String var1);

   void printMessage(String var1);
}

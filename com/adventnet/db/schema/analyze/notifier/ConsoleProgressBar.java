package com.adventnet.db.schema.analyze.notifier;

import com.adventnet.mfw.ConsoleOut;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class ConsoleProgressBar implements SchemaAnalyzerProgressNotifier {
   private StringBuilder progress;
   private int total;
   private Set<String> tableNameList = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   private List<String> tableNames = new ArrayList<>();

   @Override
   public void initialize(int total, List<String> tableNames) {
      this.total = total;
      this.progress = new StringBuilder(60);
      this.tableNames = tableNames;
   }

   @Override
   public void updateProgress(String tableName) {
      if (!this.tableNameList.contains(tableName)) {
         this.tableNameList.add(tableName);
         this.updateProgressBar(this.tableNameList.size(), this.total);
      }
   }

   @Override
   public void printMessage(String message) {
      ConsoleOut.println(message);
   }

   private void updateProgressBar(int processed, int total) {
      char[] charcters = new char[]{'|', '/', '-', '\\'};
      String format = "\r%3d%% %s %c";
      int percent = processed * 100 / total;
      int remainingchars = percent / 2 - this.progress.length();

      while (remainingchars-- > 0) {
         this.progress.append('#');
      }

      ConsoleOut.print(String.format(format, percent, this.progress, charcters[processed % charcters.length]));
      if (processed == total) {
         ConsoleOut.println("");
      }
   }
}

package com.manageengine.ads.fw.db.changedb;

import com.adventnet.db.migration.notifier.ConsoleProgressNotifier;
import com.adventnet.mfw.ConsoleOut;

public class ADSConsoleProgressNotifier extends ConsoleProgressNotifier {
   protected void printProgressInConsole(String message, int total, int processed) {
      int pers = processed * 100 / total;
      String completed = "";
      if (pers != 0) {
         completed = new String(new char[pers / 2]).replace("\u0000", "=");
      }

      String msgToBePrinted = String.format("[%-50s] %3d%% %s %5d/%-5d\r", completed, pers, message, processed, total);
      ConsoleOut.print(msgToBePrinted);
      if (pers == 100) {
         ConsoleOut.println("");
      }
   }
}

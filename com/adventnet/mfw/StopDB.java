package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;

public class StopDB {
   public static void main(String[] args) throws Exception {
      LoggerUtil.initLog("stopDB");
      stopDBServer();
   }

   public static void stopDBServer() throws Exception {
      try {
         System.setProperty("stopscript", "true");
         Starter.loadSystemProperties();
         Starter.LoadJars();
         Starter.getNewServerClassInstance().stopDB();
         System.exit(0);
      } catch (Exception var1) {
         var1.printStackTrace();
         ConsoleOut.println(var1.getMessage());
         throw var1;
      }
   }
}

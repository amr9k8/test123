package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;

public class StartDB {
   public static void main(String[] args) throws Exception {
      LoggerUtil.initLog("startDB");
      startDBServer();
   }

   public static void startDBServer() throws Exception {
      try {
         System.setProperty("startscript", "true");
         Starter.loadSystemProperties();
         Starter.LoadJars();
         Starter.getNewServerClassInstance().startDB();
         System.exit(0);
      } catch (Exception var1) {
         ConsoleOut.println("Exception occured while starting server. Kindly refer logs.");
         var1.printStackTrace();
         throw var1;
      }
   }
}

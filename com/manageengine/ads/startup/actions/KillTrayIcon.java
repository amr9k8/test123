package com.manageengine.ads.startup.actions;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.logging.Level;
import java.util.logging.Logger;

public class KillTrayIcon {
   private static Logger logger = Logger.getLogger("KillTrayIcon");

   public static void main(String[] args) throws Exception {
      String productHome = new File(System.getProperty("server.home")).getAbsolutePath();
      productHome = productHome.replaceFirst("\\\\bin\\\\..", "");

      try {
         String[] command = new String[]{
            "WMIC",
            "PROCESS",
            "where",
            "(NAME='java.exe' AND commandline like '%com.manageengine.ads.startup.trayicon.TrayIconHandler%' AND ExecutablePath LIKE '"
               + productHome.replaceAll("\\\\", "\\\\\\\\")
               + "%')",
            "call",
            "terminate"
         };
         ProcessBuilder pb = new ProcessBuilder(command);
         Process process = pb.start();
         BufferedReader inStreamReader = new BufferedReader(new InputStreamReader(process.getInputStream()));
         StringBuilder output = new StringBuilder();

         String s;
         while ((s = inStreamReader.readLine()) != null) {
            output.append(s);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, " Exception while killing TrayIcon :: ", (Throwable)var8);
      }
   }
}

package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;
import com.zoho.conf.Configuration;
import java.net.URLClassLoader;

public class ReinitializeDB {
   public static void main(String[] args) throws Exception {
      String forceful = "false";
      LoggerUtil.initLog("reinitialize");
      if (args.length > 0) {
         forceful = args[0];
      }

      reinitDB(forceful);
   }

   public static void reinitDB(String forceful) throws Exception {
      boolean allTables = forceful.equalsIgnoreCase("true");
      Starter.loadSystemProperties();
      Starter.LoadJars();
      URLClassLoader ucl = (URLClassLoader)Thread.currentThread().getContextClassLoader();
      Thread.currentThread().setContextClassLoader(ucl);
      String serverClassStr = Configuration.getString("server.class");
      Class serverClass = ucl.loadClass(serverClassStr);
      var server = (ServerInterface & ServerInterface)serverClass.newInstance();
      if (server.reinitialize(allTables) == 0) {
         System.exit(0);
      } else {
         System.exit(1);
      }
   }
}

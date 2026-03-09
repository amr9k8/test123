package com.adventnet.mfw;

import com.adventnet.mfw.logging.LoggerUtil;
import com.zoho.mickey.tools.crypto.KeyModifier;
import java.util.logging.Logger;

public class ChangeECTag {
   static Logger out = Logger.getLogger(ChangeECTag.class.getName());

   public static void main(String[] args) throws Exception {
      try {
         Starter.loadSystemProperties();
         String logFileName = "ChangeECTag";
         LoggerUtil.initLog(logFileName);
         Starter.initialize();
         Starter.LoadJars();
         String className = System.getProperty("key.modifier.main.class", "com.zoho.mickey.tools.crypto.ECTagModifier");
         out.info("key.modifier.main.class ::: " + className);
         KeyModifier modifier = (KeyModifier)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
         modifier.changeKey(args.length > 0 ? args[0] : null);
         System.exit(0);
      } catch (Throwable var4) {
         ConsoleOut.println("Exception occurred: " + var4.getMessage());
         var4.printStackTrace();
         ConsoleOut.println("Please refer logs!!");
         System.exit(-1);
      }
   }
}

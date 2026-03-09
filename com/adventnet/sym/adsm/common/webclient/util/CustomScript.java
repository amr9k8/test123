package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import com.adventnet.sym.adsm.common.server.util.RunCmd;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.Hashtable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CustomScript {
   private static Logger logger = Logger.getLogger(CustomScript.class.getName());
   private static final String ERR_DISABLED_IN_DEMO = "Execution of custom script is disabled in online demo";
   private static final String ERR_SCRIPT_EXEC_FAILED = "Execution of the Custom Script failed.";
   private static final String SCRIPT_EXEC_SUCCESS = "Execution of the Custom Script was successful.";
   private static final String ERR_COMMAND_IS_EMPTY = "The Custom Script empty is empty";

   public static void runCustomScript(String command, Hashtable keyPairValue) {
      if (CommonUtil.isDemo()) {
         logger.log(Level.INFO, "Execution of custom script is disabled in online demo");
      } else {
         String CUSTOM_SCRIPT_SAFE_EXECUTION = ADSSPPersUtil.getSyMParameter("CUSTOM_SCRIPT_SAFE_EXECUTION");
         if (command != null && !command.equals("")) {
            if (CUSTOM_SCRIPT_SAFE_EXECUTION != null && CUSTOM_SCRIPT_SAFE_EXECUTION.equalsIgnoreCase("true")) {
               runCustomScriptSafe(command, keyPairValue);
            } else {
               command = FormatUtil.getNameFormats(null, command, null, null, keyPairValue, false);
               runCustomScriptUnsafe(command);
            }
         }
      }
   }

   public static void runCustomScriptSafe(String command, Hashtable keyPairValue) {
      try {
         ExecutorService executor = Executors.newSingleThreadExecutor();
         CustomScriptCallable customScriptCallable = new CustomScriptCallable(command, keyPairValue);
         Future<JSONObject> customScriptFuture = executor.submit(customScriptCallable);
         JSONObject result = customScriptFuture.get();
         if (result.has("ERROR")) {
            logger.log(Level.INFO, "Execution of the Custom Script failed.");
            logger.log(Level.INFO, (String)result.get("ERROR"));
         } else if (result.has("OUTPUT")) {
            logger.log(Level.INFO, "Execution of the Custom Script was successful.");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void runCustomScriptUnsafe(String command) {
      try {
         RunCmd runc = new RunCmd(command, 1000L);
         runc.start();

         do {
            try {
               Thread.sleep(100L);
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         } while (!runc.finished);

         String status = runc.stderr.toString();
         logger.log(Level.INFO, "The Status : " + status);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}

package com.adventnet.tools.update.installer.log;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.installer.UpdateManagerParser;
import java.util.Properties;

public class UpdateManagerLogManager {
   private static UpdateManagerLogInterface smartLogImpl = null;

   public UpdateManagerLogManager(String confFilePath) {
      smartLogImpl = this.getLogImpl(confFilePath);
   }

   private UpdateManagerLogInterface getLogImpl(String confFilePath) {
      Class logImplClass = null;
      UpdateManagerParser ump = new UpdateManagerParser(confFilePath);
      Properties logImplClassProps = ump.getLogImplClassProps();
      String logImplClassName = null;
      if (logImplClassProps != null) {
         logImplClassName = (String)logImplClassProps.remove("className");
      }

      if (logImplClassName == null) {
         logImplClassName = "com.adventnet.tools.update.installer.log.UpdateManagerLogImpl";
      }

      try {
         logImplClass = Class.forName(logImplClassName);
      } catch (ClassNotFoundException var9) {
         CommonUtil.printError("Unable to load LogImpl Class " + logImplClassName);
      }

      try {
         if (UpdateManagerLogInterface.class.isAssignableFrom(logImplClass)) {
            smartLogImpl = (UpdateManagerLogInterface)logImplClass.newInstance();
            if (logImplClassProps == null) {
               logImplClassProps = new Properties();
            }

            smartLogImpl.init(logImplClassProps);
         } else {
            CommonUtil.printError("Class " + logImplClassName + " doesn't implement " + "UpdateManagerLogInterface interface");
         }
      } catch (InstantiationException var7) {
         CommonUtil.printError("Unable to instantiate LogImpl Class " + logImplClassName);
      } catch (IllegalAccessException var8) {
         CommonUtil.printError("Unable to access LogImpl Class " + logImplClassName);
      }

      return smartLogImpl;
   }

   public UpdateManagerLogInterface getLogInterface() {
      return smartLogImpl;
   }

   public static void log(String message) {
      smartLogImpl.log(message);
   }

   public static void log(String message, int level) {
      smartLogImpl.log(message, level);
   }

   public static void fail(String message) {
      smartLogImpl.fail(message);
   }

   public static void fail(String message, Throwable e) {
      smartLogImpl.fail(message, e);
   }

   public static void dispose() {
      smartLogImpl = null;
   }

   public static void close() {
      smartLogImpl.close();
   }
}

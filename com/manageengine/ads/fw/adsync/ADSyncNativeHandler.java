package com.manageengine.ads.fw.adsync;

import com.manageengine.ads.fw.common.ldap.ad.ADSADListener;
import com.manageengine.ads.fw.ldap.ad.ADSADErrorHandler;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncNativeHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   private static native Properties GetModifiedObjectsByCookie(
      Properties var0,
      String var1,
      ArrayList var2,
      int[] var3,
      String var4,
      ADSADListener var5,
      String var6,
      long var7,
      boolean var9,
      ADSADErrorHandler var10,
      boolean var11
   );

   private static native Properties GetModifiedObjectsByUSN(
      Properties var0,
      String var1,
      ArrayList var2,
      String var3,
      String var4,
      String var5,
      ADSADListener var6,
      String var7,
      boolean var8,
      ADSADErrorHandler var9,
      boolean var10
   );

   private static native Properties GetQueryedObjects(
      Properties var0,
      String var1,
      ArrayList var2,
      String var3,
      String var4,
      String var5,
      ADSADListener var6,
      String var7,
      boolean var8,
      ADSADErrorHandler var9
   );

   private static native void InitializeClassIDs();

   private static native void CleanupClassIDs();

   private static void handleError(ADSADErrorHandler errHdlr, Object objectName) throws Exception {
      errHdlr.checkForException(objectName);
   }

   public static Properties getModifiedObjects(
      Properties p, String searchString, ArrayList objectAttrib, int[] cookie, String dcName, String baseDn, long searchPref, ADSADListener listener
   ) throws Exception {
      return getModifiedObjects(p, searchString, objectAttrib, cookie, dcName, baseDn, searchPref, listener, false, false);
   }

   public static Properties getModifiedObjects(
      Properties p,
      String searchString,
      ArrayList objectAttrib,
      int[] cookie,
      String dcName,
      String baseDn,
      long searchPref,
      ADSADListener listener,
      boolean excludeSubTreeSearch
   ) throws Exception {
      return getModifiedObjects(p, searchString, objectAttrib, cookie, dcName, baseDn, searchPref, listener, false, excludeSubTreeSearch);
   }

   public static Properties getModifiedObjects(
      Properties p,
      String searchString,
      ArrayList objectAttrib,
      int[] cookie,
      String dcName,
      String baseDn,
      long searchPref,
      ADSADListener listener,
      boolean managedByAsDN,
      boolean excludeSubTreeSearch
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      Properties prop = GetModifiedObjectsByCookie(
         p, searchString, objectAttrib, cookie, dcName, listener, baseDn, searchPref, managedByAsDN, errHdlr, excludeSubTreeSearch
      );
      handleError(errHdlr, p.get("DOMAIN_NAME"));
      return prop;
   }

   public static Properties getModifiedObjects(
      Properties p,
      String searchString,
      ArrayList objectAttrib,
      String prevHighestUSN,
      String dcName,
      String invocationId,
      String baseDn,
      ADSADListener listener
   ) throws Exception {
      return getModifiedObjects(p, searchString, objectAttrib, prevHighestUSN, dcName, invocationId, baseDn, listener, false, false);
   }

   public static Properties getModifiedObjects(
      Properties p,
      String searchString,
      ArrayList objectAttrib,
      String prevHighestUSN,
      String dcName,
      String invocationId,
      String baseDn,
      ADSADListener listener,
      boolean excludeSubTreeSearch
   ) throws Exception {
      return getModifiedObjects(p, searchString, objectAttrib, prevHighestUSN, dcName, invocationId, baseDn, listener, false, excludeSubTreeSearch);
   }

   public static Properties getModifiedObjects(
      Properties p,
      String searchString,
      ArrayList objectAttrib,
      String prevHighestUSN,
      String dcName,
      String invocationId,
      String baseDn,
      ADSADListener listener,
      boolean managedByAsDN,
      boolean excludeSubTreeSearch
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      Properties prop = GetModifiedObjectsByUSN(
         p, searchString, objectAttrib, prevHighestUSN, dcName, invocationId, listener, baseDn, managedByAsDN, errHdlr, excludeSubTreeSearch
      );
      handleError(errHdlr, p.get("DOMAIN_NAME"));
      return prop;
   }

   public static Properties getQueryedObjects(
      Properties p,
      String searchString,
      ArrayList objectAttrib,
      String prevHighestUSN,
      String dcName,
      String invocationId,
      String baseDn,
      ADSADListener listener,
      boolean managedByAsDN
   ) throws Exception {
      ADSADErrorHandler errHdlr = new ADSADErrorHandler();
      Properties prop = GetQueryedObjects(p, searchString, objectAttrib, prevHighestUSN, dcName, invocationId, listener, baseDn, managedByAsDN, errHdlr);
      handleError(errHdlr, p.get("DOMAIN_NAME"));
      return prop;
   }

   static {
      try {
         logger.log(Level.INFO, "ADSyncNativeHandler loadLibrary : ManageEngineADSADSync.dll");
         System.loadLibrary("ManageEngineADSADSync");
         InitializeClassIDs();
         logger.log(Level.INFO, "Calling Initialize classIDs from java in Static Block..");
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}

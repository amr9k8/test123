package com.zoho.waf.util;

import com.adventnet.iam.IAMProxy;
import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.User;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class AccountsImplUtil {
   private static final Logger LOGGER = Logger.getLogger(AccountsImplUtil.class.getName());
   private static boolean isIAMSupported;

   public static String getCurrentUserZUIDAsString() {
      long zuid = getCurrentUserZUID();
      return zuid != -1L ? String.valueOf(zuid) : null;
   }

   public static long getCurrentUserZUID() {
      if (isIAMSupported) {
         User user = IAMUtil.getCurrentUser();
         if (user != null) {
            return user.getZUID();
         }
      }

      return -1L;
   }

   public static String getServicePublicKey(String serviceName, String keyLabel) {
      return isIAMSupported ? IAMProxy.getInstance().getServiceAPI().getService(serviceName).getPublicKey() : null;
   }

   public static boolean isIAMSupported() {
      return isIAMSupported;
   }

   static {
      try {
         Class.forName("com.adventnet.iam.IAMUtil");
         isIAMSupported = true;
      } catch (Throwable var1) {
         LOGGER.log(Level.WARNING, "IAM not supported. Exception: {0}", var1.getMessage());
      }
   }
}

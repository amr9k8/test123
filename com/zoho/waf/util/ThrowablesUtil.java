package com.zoho.waf.util;

import java.util.logging.Logger;

public final class ThrowablesUtil {
   private static final Logger LOGGER = Logger.getLogger(ThrowablesUtil.class.getName());

   public static Throwable getExceptionCause(Exception ex) {
      Throwable cause = ex.getCause();

      Throwable rootCause;
      for (rootCause = ex; cause != null; cause = cause.getCause()) {
         rootCause = cause;
      }

      return rootCause;
   }
}

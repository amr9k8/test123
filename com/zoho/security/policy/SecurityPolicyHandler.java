package com.zoho.security.policy;

import com.zoho.waf.util.StringUtil;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public abstract class SecurityPolicyHandler {
   private static final Logger LOGGER = Logger.getLogger(SecurityPolicyHandler.class.getName());
   private static Map<String, Constructor<?>> customHandlers = new HashMap<>();
   protected String type = null;

   public SecurityPolicyHandler(String type) {
      LOGGER.log(Level.FINEST, "No need to store any data");
   }

   public String getType() {
      return this.type;
   }

   public static synchronized void registerCustomHandler(String type, Class<?> classObj) {
      if (SecurityPolicyHandler.class.isAssignableFrom(classObj)) {
         try {
            Constructor<?> cosnst = classObj.getConstructor(String.class);
            customHandlers.put(type, cosnst);
            return;
         } catch (SecurityException | NoSuchMethodException var3) {
            LOGGER.log(
               Level.SEVERE,
               "No valid constructor found for the Custom Handler. Class Name : {0}, Exception : {1}",
               new Object[]{classObj.getName(), var3.getMessage()}
            );
         }
      } else {
         LOGGER.log(Level.SEVERE, "Passed handler is not extended the SecurityPolicyHandler class. Class Name : {0}", classObj.getName());
      }

      throw new SecurityPolicyException("INVALID_HANDLER");
   }

   public static SecurityPolicyHandler getInstance(String type, String value) {
      SecurityPolicyHandler.POLICY policy = SecurityPolicyHandler.POLICY.valueOf(StringUtil.toUpperCase(type));
      switch (policy) {
         case IP:
            return new IPPolicy(value);
         case GEO_LOCATION:
            return new GeoLocationPolicy(value);
         default:
            Constructor<?> constructor = customHandlers.get(type);
            if (constructor != null) {
               try {
                  return (SecurityPolicyHandler)constructor.newInstance(value);
               } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException | InstantiationException var5) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Exception occurred while creating instance for type : {0}, Class Name : {1}, Exception : {2}",
                     new Object[]{type, constructor.getClass().getName(), var5.getMessage()}
                  );
               }
            }

            throw new SecurityPolicyException("INVALID_HANDLER_NAME");
      }
   }

   public abstract boolean isAccessAllowed(HttpServletRequest var1);

   public static enum POLICY {
      IP,
      GEO_LOCATION;
   }
}

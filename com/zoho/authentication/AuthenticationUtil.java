package com.zoho.authentication;

import com.adventnet.persistence.PersistenceInitializer;
import java.util.List;
import java.util.Locale;

public class AuthenticationUtil {
   private static AuthInterface authObject;

   public static Long getAccountID() {
      checkNull();
      return authObject.getAccountID();
   }

   public static String getLoginName() {
      checkNull();
      return authObject.getLoginName();
   }

   public static Long getUserID() {
      checkNull();
      return authObject.getUserID();
   }

   public static boolean isUserExists(String role) {
      checkNull();
      return authObject.isUserExists(role);
   }

   public static List<Long> getAccountIDs(List<String> roles) throws Exception {
      checkNull();
      return authObject.getAccountIDs(roles);
   }

   public static Locale getLocale() {
      checkNull();
      return authObject.getLocale();
   }

   public static boolean isUserAuthenticated() {
      checkNull();
      return authObject.isUserAuthenticated();
   }

   private static void checkNull() {
      if (authObject == null) {
         throw new RuntimeException(
            "The configuration property 'auth.interface' must be set before using AuthenticationUtil and its APIs. Refer the Wiki to know more."
         );
      }
   }

   static {
      String authClassName = PersistenceInitializer.getConfigurationValue("auth.interface");
      if (authClassName != null && !authClassName.isEmpty()) {
         try {
            authObject = (AuthInterface)Class.forName(authClassName).newInstance();
         } catch (Exception var2) {
            new RuntimeException("couldn't initialize AuthInterface class - > " + authClassName);
         }
      } else {
         throw new RuntimeException(
            "The configuration property 'auth.interface' must be set before using AuthenticationUtil and its APIs. Refer the Wiki to know more."
         );
      }
   }
}

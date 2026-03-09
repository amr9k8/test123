package com.zoho.waf.api.auth;

import com.adventnet.iam.filter.AuthenticationProviderImpl;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.plugin.servlet.SFTempWAFRequestWrapper;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class SFTempSystemAuthUtil {
   private static final Logger LOGGER = Logger.getLogger(SFTempSystemAuthUtil.class.getName());

   static String getServicePublicKey(HttpRequestDefinition request, String serviceName, String keyLabel) {
      SFTempWAFRequestWrapper tempWrappedReq = (SFTempWAFRequestWrapper)request;
      Object authProvider = tempWrappedReq.getAuthProvider();
      if (authProvider instanceof AuthenticationProviderImpl) {
         return keyLabel == null
            ? ((AuthenticationProviderImpl)authProvider).getServicePublicKey(serviceName)
            : ((AuthenticationProviderImpl)authProvider).getServicePublicKey(serviceName, keyLabel);
      } else {
         try {
            Class<?> sfPropertiesClass = Class.forName("com.adventnet.iam.security.SecurityFilterProperties");
            Object sfPropertiesInstance = sfPropertiesClass.getMethod("getInstance", HttpServletRequest.class).invoke(sfPropertiesClass, tempWrappedReq);
            authProvider = sfPropertiesClass.getMethod("getAuthenticationProvider").invoke(sfPropertiesInstance);
            return keyLabel == null
               ? (String)authProvider.getClass().getMethod("getServicePublicKey", String.class).invoke(authProvider, serviceName)
               : (String)authProvider.getClass().getMethod("getServicePublicKey", String.class, String.class).invoke(authProvider, serviceName, keyLabel);
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Exception occurred while fetching public key : {0}", (Throwable)var7);
            return null;
         }
      }
   }
}

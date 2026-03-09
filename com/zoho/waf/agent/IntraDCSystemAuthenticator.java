package com.zoho.waf.agent;

import com.zoho.waf.agent.call.HttpCall;
import com.zoho.waf.agent.error.WAFAgentException;
import java.security.PrivateKey;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IntraDCSystemAuthenticator implements AgentAuthenticator {
   private static final Logger LOGGER = Logger.getLogger(IntraDCSystemAuthenticator.class.getName());
   private static final String SYSTEM_AUTH_HEADER = "SystemAuth";
   private final String appName;
   private final PrivateKey privateKey;

   public IntraDCSystemAuthenticator(String appName, PrivateKey privateKey) throws WAFAgentException {
      this.appName = appName;
      this.privateKey = privateKey;
      if (privateKey == null) {
         LOGGER.log(Level.WARNING, "System auth key not configured");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.SYSTEM_AUTH_KEY_NOT_CONFIGURED);
      }
   }

   public IntraDCSystemAuthenticator(String appName, String privateKey) throws WAFAgentException {
      this(appName, WAFSystemAuthUtil.getPrivateKeyInstance(privateKey));
   }

   @Override
   public void authenticate(HttpCall httpCall) throws WAFAgentException {
      String iscSignature = WAFSystemAuthUtil.getSignature(this.appName, this.privateKey);
      httpCall.addHeader("Authorization", "SystemAuth " + iscSignature);
   }
}

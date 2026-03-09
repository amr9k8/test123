package com.zoho.waf.agent.trace;

import com.zoho.waf.agent.WAFAgent;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.IPUtil;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TraceIDGenerator {
   private static final Logger LOGGER = Logger.getLogger(TraceIDGenerator.class.getName());
   private WAFAgent wafAgent;
   private SecureRandom secureRandom = null;

   public TraceIDGenerator(WAFAgent wafAgent) throws WAFAgentException {
      this.wafAgent = wafAgent;
      this.generateInstanceSecureRandom();
   }

   private void generateInstanceSecureRandom() throws WAFAgentException {
      try {
         this.secureRandom = SecureRandom.getInstance("SHA1PRNG", "SUN");
      } catch (NoSuchProviderException | NoSuchAlgorithmException var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while creating securerandom instance , error message  : {0} ", var2.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.TRACE_ID_GENERATOR_INITIALIZED_FAILED, var2);
      }
   }

   public String generateTraceId() {
      String ipAddressInHex = Long.toHexString(IPUtil.ipToLong(this.wafAgent.getIp()));
      String traceId = ipAddressInHex + String.valueOf(System.currentTimeMillis()) + this.secureRandom.nextInt(999);
      return HashUtil.getHash(traceId, HashUtil.HashType.MD5);
   }
}

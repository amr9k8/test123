package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.ExecutionTimer;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.format.DataFormat;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class WAFAgentCACerts implements WAFPackage {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentCACerts.class.getName());
   public static final String CACERTS_PACKAGE_NAME = "CACerts";
   private final String checksum;

   WAFAgentCACerts() throws WAFAgentException {
      try {
         this.checksum = getCACertChecksum();
      } catch (IOException var2) {
         throw new WAFAgentException(GeneralErrorCode.IOEXCEPTION, var2);
      }
   }

   public WAFAgentCACerts(DataFormat cacertData) {
      this.checksum = cacertData.getString("CHECKSUM");
   }

   @Override
   public String getName() {
      return "CACerts";
   }

   @Override
   public String getVersion() {
      return null;
   }

   @Override
   public String getChecksum() {
      return this.checksum;
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(this.checksum);
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         WAFAgentCACerts other = (WAFAgentCACerts)obj;
         if (this.checksum == null) {
            if (other.checksum != null) {
               return false;
            }
         } else if (!this.checksum.equals(other.checksum)) {
            return false;
         }

         return true;
      }
   }

   private static String getCACertChecksum() throws IOException {
      ExecutionTimer timer = ExecutionTimer.startInstance();
      String cacertFilePath = System.getProperty("java.home") + File.separator + "lib" + File.separator + "security" + File.separator + "cacerts";
      File cacertFile = new File(cacertFilePath);
      String caCertHash = HashUtil.getHash(cacertFile, HashUtil.HashType.SHA512);
      LOGGER.log(Level.WARNING, "CACerts , File Hash Array Time taken   : {0}  ", new Object[]{timer.getExecutionTime()});
      return caCertHash;
   }
}

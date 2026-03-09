package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import java.io.DataInput;
import java.io.DataOutput;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Message;
import org.jgroups.auth.AuthToken;
import org.jgroups.util.Bits;

public class CustomAuthToken extends AuthToken {
   private String authValue = null;
   private static Logger adsLogger = Logger.getLogger("ADSLogger");

   public void init() throws Exception {
      this.authValue = this.getAuthKey();
   }

   private String getAuthKey() {
      String value = ClusterUtil.getClusterParam("CLUSTER_AUTH_VALUE");
      String encryptionKey = ClusterUtil.getClusterParam("CLUSTER_EC_KEY");
      if (value == null) {
         value = ClusterHandler.generateAuthKey(false);
      }

      return value;
   }

   public String getName() {
      return this.getClass().getSimpleName();
   }

   public int size() {
      return 0;
   }

   public boolean authenticate(AuthToken authToken, Message message) {
      this.refreshToken();
      boolean result = false;
      if (authToken instanceof CustomAuthToken && this.isAllowed(message)) {
         CustomAuthToken custAuthToken = (CustomAuthToken)authToken;
         String encryptionKey = ClusterUtil.getClusterParam("CLUSTER_EC_KEY");

         try {
            if (this.getAuthKey() != null && custAuthToken.authValue != null && this.getAuthKey().equals(custAuthToken.authValue)) {
               adsLogger.log(Level.INFO, "Token match");
               result = true;
            }
         } catch (Exception var7) {
            adsLogger.log(Level.INFO, "Error while authentication", (Throwable)var7);
         }
      }

      return result;
   }

   private void refreshToken() {
      try {
         this.authValue = this.getAuthKey();
      } catch (Exception var2) {
         adsLogger.log(Level.INFO, "Error while refreshing auth token", (Throwable)var2);
      }
   }

   private boolean isAllowed(Message message) {
      return true;
   }

   public void writeTo(DataOutput dataOutput) throws Exception {
      Bits.writeString(this.authValue, dataOutput);
   }

   public void readFrom(DataInput dataInput) throws Exception {
      this.authValue = Bits.readString(dataInput);
   }

   public void start() throws Exception {
      super.start();
   }

   public void stop() {
      super.stop();
   }
}

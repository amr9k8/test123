package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zoho;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

public class ZohoAuthentication implements AuthenticationInterface {
   private static final Logger LOGGER = Logger.getLogger("IDMFLogger");
   private JSONObject status;
   private ZohoAPIAction zApiAction = null;

   public ZohoAuthentication() {
      this.status = new JSONObject();
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      try {
         LOGGER.log(Level.FINE, "Gonna fetch user to validate the AuthToken in Zoho.");
         Document document = this.getZohoAPIInstance(details).fetchUsers(0, 1);
         NodeList nl = document.getElementsByTagNameNS("http://www.w3.org/2005/Atom", "entry");
         LOGGER.log(Level.FINE, "User details fetched to validate AuthToken. No of Users received was : {0}", nl.getLength());
         return nl.getLength() > 0;
      } catch (ZohoException var4) {
         this.status.put("eSTATUS", var4.getMessage());
         throw var4;
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, null, var5);
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
         throw new ZohoException(ADSErrorHandler.getFormattedError("00009"));
      }
   }

   private ZohoAPIAction getZohoAPIInstance(JSONObject details) throws JSONException, ZohoException {
      try {
         if (this.zApiAction == null) {
            String domain = details.optString("DOMAIN_NAME", null);
            String authToken = details.has("AUTH_TOKEN")
               ? details.optString("AUTH_TOKEN", null)
               : details.getJSONObject("PARAMS").optString("AUTH_TOKEN", null);
            if (authToken == null || authToken.length() < 1) {
               throw new ZohoException(ZohoException.ErrorCode.API106);
            }

            LOGGER.log(Level.FINE, "Creating instance of ZBAction for Domain : {0}, Auth Token length : {1}", new Object[]{domain, authToken.length()});
            this.zApiAction = new ZohoAPIAction(domain, authToken);
         }

         return this.zApiAction;
      } catch (ZohoException var4) {
         this.status.put("eSTATUS", var4.getMessage());
         throw var4;
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, null, var5);
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
         throw new ZohoException(ADSErrorHandler.getFormattedError("00009"));
      }
   }
}

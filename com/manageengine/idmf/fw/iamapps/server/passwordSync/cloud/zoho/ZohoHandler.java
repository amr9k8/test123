package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zoho;

import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.client.IDMAppsAPI;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ZohoHandler extends IDMBasePasswordSyncAppImpl {
   private static final Logger LOGGER = Logger.getLogger("IDMFLogger");
   ZohoAuthentication zauth = new ZohoAuthentication();
   private JSONObject status;
   private ZohoAPIAction zApiAction = null;

   public ZohoHandler() {
      this.status = new JSONObject();
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.zauth.authenticate(details);
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      try {
         String endUserName = details.optString("END_USER_NAME", null);
         String newPassword = details.optString("NEW_PASSWORD", null);
         Boolean isAutoLinked = details.optBoolean("IS_AUTO_LINKING_ENABLED");
         this.setProxySettings();
         LOGGER.log(Level.FINE, "Gonna reset the password for the user : {0}, Password Length : {1}", new Object[]{endUserName, newPassword.length()});
         ZohoAPIAction zaa = this.getZohoAPIInstance(details);
         String userEmail = (String)details.get("END_USER_NAME");
         if (!isAutoLinked && !StrUtil.isValidEmailID(userEmail)) {
            userEmail = userEmail + "@" + zaa.getDomainName();
         }

         Document document = zaa.getUser(userEmail);
         if (document == null) {
            throw new ZohoException(ZohoException.ErrorCode.U101);
         } else {
            NodeList loginNL = document.getElementsByTagNameNS("http://schemas.api.zoho.com/accounts/v1", "login");
            LOGGER.log(Level.FINE, "Login NodeList size : {0}", loginNL.getLength());
            if (loginNL.getLength() < 1) {
               Node userNode = document.getElementsByTagNameNS("http://www.w3.org/2005/Atom", "entry").item(0);
               Element loginElement = document.createElementNS("http://schemas.api.zoho.com/accounts/v1", "zb:login");
               loginElement.setAttribute("password", newPassword);
               userNode.appendChild(loginElement);
            } else {
               ((Element)loginNL.item(0)).setAttribute("password", newPassword);
            }

            Element propertiesElement = (Element)document.getElementsByTagNameNS("http://schemas.api.zoho.com/accounts/v1", "properties").item(0);
            String uniqueId = propertiesElement.getAttribute("unique-id");
            LOGGER.log(Level.FINE, "Gonna reset Password for the user : {0}, Unique Id : {1}", new Object[]{endUserName, uniqueId});
            zaa.updateUser(uniqueId, document);
            LOGGER.log(Level.FINE, "Password reset successful for the user : {0}, Unique Id : {1}", new Object[]{endUserName, uniqueId});
            this.status.put("sSTATUS", "idm.nonad.pwdsync.zoho.password_reset_success");
         }
      } catch (ZohoException var11) {
         String message = var11.getMessage();
         if (JSONUtil.isJSONValid(message)) {
            JSONObject errorMsgObj = new JSONObject(message);
            String customErrMsg = IDMAppsAPI.setIDMErrorMessage(errorMsgObj.optString("ERROR_CODE", null));
            if (!customErrMsg.isEmpty()) {
               message = customErrMsg;
            }
         }

         if ("idm.iamapps.pwdsync.error.internal_error".equals(message)) {
            message = "idm.nonad.pwdsync.zoho.internal_error";
         }

         this.status.put("eSTATUS", message);
         throw var11;
      } catch (Exception var12) {
         LOGGER.log(Level.WARNING, null, var12);
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zoho.internal_error");
         if (var12.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }

         throw new ZohoException("idm.nonad.pwdsync.zoho.internal_error");
      }
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.resetPassword(details);
      this.status.put("sSTATUS", "idm.nonad.pwdsync.zoho.password_change_success");
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      try {
         String username = (String)details.get("USER_NAME");
         String password = (String)details.get("PASSWORD");
         LOGGER.log(Level.FINE, "Gonna connectAccount for the user : {0}, Password Length : {1}", new Object[]{username, password.length()});
         ZohoAPIAction zaa = this.getZohoAPIInstance(details);
         String email = username + "@" + zaa.getDomainName();
         boolean verified = ZohoAPIAction.verifyPassword(email, password);
         if (!verified) {
            throw new ZohoException(ZohoException.ErrorCode.AUTH001);
         } else {
            Document userDocument = zaa.getUser(email);
            if (userDocument == null) {
               throw new ZohoException(ZohoException.ErrorCode.U101);
            } else {
               Element propertiesElement = (Element)userDocument.getElementsByTagNameNS("http://schemas.api.zoho.com/accounts/v1", "properties").item(0);
               String uniqueId = propertiesElement.getAttribute("unique-id");
               LOGGER.log(Level.FINE, "Unique Id : {0} for User : {1}", new Object[]{uniqueId, username});
               if (uniqueId == null) {
                  throw new ZohoException(ZohoException.ErrorCode.U101);
               } else {
                  return verified;
               }
            }
         }
      } catch (ZohoException var10) {
         ZohoException zex = var10;
         if (var10.getMessage() == ZohoException.ErrorCode.API102.getIDMMessage()) {
            zex = new ZohoException(ZohoException.ErrorCode.API102);
         }

         this.status.put("eSTATUS", zex.getMessage());
         throw zex;
      } catch (Exception var11) {
         LOGGER.log(Level.WARNING, null, var11);
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zoho.internal_error");
         throw new ZohoException("idm.nonad.pwdsync.zoho.internal_error");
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
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zoho.internal_error");
         throw new ZohoException("idm.nonad.pwdsync.zoho.internal_error");
      }
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS"));
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS"));
         }
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, null, var2);
      }

      return this.status;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}

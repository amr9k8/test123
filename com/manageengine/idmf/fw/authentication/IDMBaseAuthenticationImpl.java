package com.manageengine.idmf.fw.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMBaseAuthenticationImpl implements IDMAuthentication {
   private static Logger logger = Logger.getLogger(IDMBaseAuthenticationImpl.class.getName());

   @Override
   public String getTagName() throws Exception {
      throw new Exception("getTagName must be defined in the base authentication class of the authenticator");
   }

   @Override
   public void constructDirectoryInfo(JSONArray userAuthenticators, String username) {
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle();
         JSONObject providerDetails = IDMAuthenticationHandler.getAuthenticationProviderForTagName(this.getTagName());
         Criteria criteria = new Criteria(new Column("IDMFAuthenticatorDetails", "AUTHENTICATOR_ID"), providerDetails.getLong("AUTHENTICATOR_ID"), 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAuthenticatorDetails", criteria.and(new Criteria(new Column("IDMFAuthenticatorDetails", "IS_ENABLED"), true, 0)));
         if (dataObject.containsTable("IDMFAuthenticatorDetails")) {
            Iterator<Row> it = dataObject.getRows("IDMFAuthenticatorDetails");

            while (it.hasNext()) {
               Row r = it.next();
               JSONObject authenticatorDetails = DBUtil.getRowAsJSON(r);
               JSONObject directoryDetails = this.getUserDirectories(authenticatorDetails.getLong("DIRECTORY_ID"), username);
               if (directoryDetails != null) {
                  JSONObject loginDirectory = new JSONObject();
                  loginDirectory.put("IS_DIRECTORY_AUTHENTICATOR", true);
                  loginDirectory.putOpt("UNIQUE_ID", authenticatorDetails.getLong("UNIQUE_ID"));
                  loginDirectory.put("DIRECTORY_ID", authenticatorDetails.getLong("DIRECTORY_ID"));
                  loginDirectory.put("AUTHENTICATOR_DISPLAY_NAME", rb.getString(providerDetails.getString("AUTHENTICATOR_DISPLAY_NAME")));
                  loginDirectory.put("TAG_NAME", providerDetails.getString("TAG_NAME"));
                  loginDirectory.put("DIRECTORY_NAME", directoryDetails.getString("DIRECTORY_NAME"));
                  loginDirectory.put("AUTHENTICATOR_NAME", authenticatorDetails.getString("AUTHENTICATOR_NAME"));
                  loginDirectory.put("LOGO_CLASS", providerDetails.getString("LOGO_CLASS"));
                  loginDirectory.put("GRANT_TYPE", providerDetails.getLong("GRANT_TYPE"));
                  loginDirectory.put("IS_PASSWORDGRANT", providerDetails.get("GRANT_TYPE").equals(IDMAuthenticationHandler.GRANT_TYPE.PASSWORD_GRANT));
                  userAuthenticators.put(loginDirectory);
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, " Exception while getting DirectoryInfo :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   @Override
   public JSONObject getUserDirectories(long directoryId, String username) {
      return null;
   }

   @Override
   public JSONObject getDirectoryInfo(Long directoryId) {
      return IDMDirectoryHandler.getDirectoryParams(directoryId);
   }

   @Override
   public String requestAuthorization(JSONObject authenticatorDetails) {
      return null;
   }

   @Override
   public JSONObject handleAuthorization(JSONObject request) {
      return null;
   }

   @Override
   public boolean verifyAuthenticatedDirectoryUser(Long directoryId, String username, String accessToken, JSONObject extraParams) {
      return false;
   }

   @Override
   public boolean verifyAuthenticatedUser(String username, String accessToken, JSONObject extraParams) {
      return false;
   }

   @Override
   public JSONObject getAuthenticationProperties() throws Exception {
      return null;
   }

   @Override
   public boolean authenticate(String loginName, String password, Long directoryId, String ipAddress, String userAgent) throws Exception {
      return false;
   }
}

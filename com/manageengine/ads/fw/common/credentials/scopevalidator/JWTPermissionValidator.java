package com.manageengine.ads.fw.common.credentials.scopevalidator;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialConstants;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class JWTPermissionValidator extends BasePermissionValidator {
   private static final Logger LOGGER = Logger.getLogger(JWTPermissionValidator.class.getName());

   @Override
   public Boolean validateCredentialPermissions(BaseCredential credential, DataObject permissionDO) {
      this.parsePermissionRule(permissionDO);
      boolean isPermissionsAvailable = Boolean.TRUE;

      try {
         JSONObject jwt = this.getDecodedTokenPayload(((Oauth2Credentials)credential).getAccessToken());

         for (int i = 0; i < this.permissionType.length(); i++) {
            JSONArray permissionArray = this.getPermissionList(this.permissionType.getString(i), permissionDO);
            JSONArray jwtArray = jwt.getJSONArray(this.permissionType.getString(i));
            if (this.permissionRule.get(i).equals(CredentialConstants.PERMISSION_RULE.ALL)) {
               isPermissionsAvailable = isPermissionsAvailable && this.checkEqualPermissions(permissionArray, jwtArray);
            } else if (this.permissionRule.get(i).equals(CredentialConstants.PERMISSION_RULE.ANY)) {
               isPermissionsAvailable = isPermissionsAvailable && this.checkContainsAny(permissionArray, jwtArray);
            }

            if (!isPermissionsAvailable) {
               return false;
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error Occurred while validating credential permissions :: " + var8.getMessage(), (Throwable)var8);
         return false;
      }

      return isPermissionsAvailable;
   }

   private JSONObject getDecodedTokenPayload(String tokenPayload) {
      try {
         String token = tokenPayload.split("\\.")[1];
         String decodedString = new String(Base64.decodeBase64(token));
         return new JSONObject(decodedString);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error Occurred while decoding JWT  :: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   private boolean checkEqualPermissions(JSONArray permissionArray, JSONArray jwtArray) {
      if (permissionArray.length() <= jwtArray.length()) {
         return false;
      } else {
         Set<Object> permissionSet = JSONUtil.jsonArrayToSet(permissionArray);
         Set<Object> jwtSet = JSONUtil.jsonArrayToSet(jwtArray);
         return jwtSet.containsAll(permissionSet);
      }
   }

   private boolean checkContainsAny(JSONArray permissionArray, JSONArray jwtArray) {
      Set<Object> permissionSet = JSONUtil.jsonArrayToSet(permissionArray);
      Set<Object> jwtSet = JSONUtil.jsonArrayToSet(jwtArray);
      Set<Object> commonElements = new HashSet<>(permissionSet);
      commonElements.retainAll(jwtSet);
      return !commonElements.isEmpty();
   }
}

package com.manageengine.adssp.server.mfa;

import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mfa.authenticators.userenumeration.SQAAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.userenumeration.VCMailAuthenticator;
import org.json.JSONObject;

public class AuthFactorToken implements MFAConstants {
   public boolean isMandatory;
   public boolean isVerified;
   public int priority;
   public long authenticatorId;

   public AuthFactorToken(Long authenticatorId, boolean isMandatory, boolean isVerified, int priority) throws Exception {
      this.authenticatorId = authenticatorId;
      this.priority = priority;
      this.isMandatory = isMandatory;
      this.isVerified = isVerified;
   }

   public AuthFactorToken(String factor) {
      this.parse(factor);
   }

   MultiFactAuthenticatorInterface toAuthenticator() throws Exception {
      return (MultiFactAuthenticatorInterface)Class.forName(this.getAuthClassName()).getConstructor(null).newInstance(null);
   }

   MultiFactAuthenticatorInterface toAuthenticator(Boolean isUserEnumerationAction) throws Exception {
      String className;
      if (isUserEnumerationAction) {
         className = this.authenticatorId == MFAConfigurationHandler.SQA_VERIFICATION_ID
            ? SQAAuthenticator.class.getName()
            : VCMailAuthenticator.class.getName();
      } else {
         className = this.getAuthClassName();
      }

      return (MultiFactAuthenticatorInterface)Class.forName(className).getConstructor(null).newInstance(null);
   }

   public String getAuthName() {
      return MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(this.authenticatorId)).optString("AUTHENTICATOR_NAME", null);
   }

   public String getAuthComponentName() {
      return MFAConfigurationHandler.getAuthenticatorDetails()
         .getJSONObject(Long.toString(this.authenticatorId))
         .optString("VERIFICATION_AUTH_COMPONENT", null);
   }

   public String getAuthClassName() {
      return MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(this.authenticatorId)).optString("AUTHENTICATOR_CLASS", null);
   }

   public void parse(JSONObject factor) {
      try {
         this.authenticatorId = factor.optLong("authenticatorId");
         this.priority = factor.optInt("priority");
         this.isMandatory = factor.optBoolean("isMandatory");
         this.isVerified = factor.optBoolean("isVerified");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public void parse(String factor) {
      try {
         this.parse(new JSONObject(factor));
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   @Override
   public String toString() {
      try {
         JSONObject jsonObject = new JSONObject();
         jsonObject.put("authenticatorId", this.authenticatorId);
         jsonObject.put("priority", this.priority);
         jsonObject.put("isMandatory", this.isMandatory);
         jsonObject.put("isVerified", this.isVerified);
         return jsonObject.toString();
      } catch (Exception var2) {
         var2.printStackTrace();
         return super.toString();
      }
   }
}

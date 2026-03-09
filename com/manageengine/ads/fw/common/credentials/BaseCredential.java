package com.manageengine.ads.fw.common.credentials;

import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import java.lang.reflect.InvocationTargetException;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class BaseCredential {
   protected Long authCredentialId = null;
   protected String subType = null;
   protected Boolean isTempCred = false;
   protected Long credentialStatus = null;
   protected CredentialType credentialType = null;
   protected String authCredName = null;
   protected String description = null;

   public Long getAuthCredentialId() {
      return this.authCredentialId;
   }

   public CredentialType getCredentialType() {
      return this.credentialType;
   }

   public String getAuthCredName() {
      return this.authCredName;
   }

   public String getDescription() {
      return this.description;
   }

   public void setCredentialType(CredentialType type) {
      this.credentialType = type;
   }

   public void setAuthCredentialId(Long authCredentialId) {
      this.authCredentialId = authCredentialId;
   }

   public void setSubType(String type) {
      this.subType = type;
   }

   public String getSubType() {
      return this.subType;
   }

   public void setIsTempCred(Boolean isTempCred) {
      this.isTempCred = isTempCred;
   }

   public Boolean isTempCred() {
      return this.isTempCred;
   }

   public void setCredentialStatus(Long credentialStatus) {
      this.credentialStatus = credentialStatus;
   }

   public Long getCredentialStatus() {
      return this.credentialStatus;
   }

   public void setAuthCredName(String authCredName) {
      this.authCredName = authCredName;
   }

   public void setDescription(String description) {
      this.description = description;
   }

   public abstract JSONObject credentialJson(boolean var1) throws JSONException;

   public JSONObject credentialObject(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = this.credentialJson(hidePassword);
      credentialJson.put("AUTH_CREDENTIAL_NAME", this.authCredName);
      credentialJson.put("DESCRIPTION", this.description);
      return credentialJson;
   }

   public BaseCredentialHandler getCredentialHandlerInstance() throws ClassNotFoundException, NoSuchMethodException, InvocationTargetException, IllegalAccessException {
      return this.credentialType != null
         ? (BaseCredentialHandler)Class.forName(this.credentialType.getHandlerClass())
            .getMethod("getInstance", CredentialType.class)
            .invoke(null, this.credentialType)
         : CredentialHandler.getInstanceFromId(this.authCredentialId);
   }

   public JSONObject getMinimalCredentialObject() {
      return this.credentialObject(true);
   }

   public String getAuthorizationToken() {
      return null;
   }

   public boolean hasExpiry() {
      return false;
   }

   public Long getExpiry() {
      return -1L;
   }
}

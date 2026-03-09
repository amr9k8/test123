package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import org.json.JSONException;
import org.json.JSONObject;

public class SNMPCredentials extends BaseCredential {
   public static final String DEFAULT_TYPE = "SNMP";
   private String transportProtocol = null;
   private String username = null;
   private String engineID = null;
   private String authProtocol = null;
   private String authPhrase = null;
   private String privProtocol = null;
   private String privPhrase = null;
   private int port = 0;
   private int snmpVersion = 0;
   private Integer secLevel = null;

   public String getTransportProtocol() {
      return this.transportProtocol;
   }

   public void setTransportProtocol(String protocol) {
      this.transportProtocol = protocol;
   }

   public String getUserName() {
      return this.username;
   }

   public void setUserName(String username) {
      if (username != null) {
         this.username = username.trim();
      } else {
         this.username = null;
      }
   }

   public int getSnmpVersion() {
      return this.snmpVersion;
   }

   public void setSnmpVersion(int version) {
      this.snmpVersion = version;
   }

   public String getEngineID() {
      return this.engineID;
   }

   public void setEngineID(String engineID) {
      this.engineID = engineID;
   }

   public Integer getSecLevel() {
      return this.secLevel;
   }

   public void setSecLevel(Integer level) {
      if (level != null && level != 0) {
         this.secLevel = level;
      } else {
         this.secLevel = null;
      }
   }

   public String getAuthProtocol() {
      return this.authProtocol;
   }

   public void setAuthProtocol(String version) {
      this.authProtocol = version;
   }

   public String getAuthPhrase() {
      return this.authPhrase;
   }

   public void setAuthPhrase(String passPhrase) {
      this.authPhrase = passPhrase;
   }

   public String getPrivProtocol() {
      return this.privProtocol;
   }

   public void setPrivProtocol(String version) {
      this.privProtocol = version;
   }

   public String getPrivhrase() {
      return this.privPhrase;
   }

   public void setPrivPhrase(String passPhrase) {
      this.privPhrase = passPhrase;
   }

   public void setPort(int port) {
      this.port = port;
   }

   public int getPort() {
      return this.port;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "SNMP");
      credentialJson.put("TRANSPORT_PROTOCOL", this.transportProtocol);
      credentialJson.put("VERSION", this.snmpVersion);
      credentialJson.put("ENGINE_ID", this.engineID);
      credentialJson.put("SECURITY_LEVEL", this.secLevel);
      credentialJson.put("PORT", this.port);
      if (!hidePassword) {
         credentialJson.put("USERNAME_OR_COMMUNITY", this.username);
         credentialJson.put("AUTH_PHRASE", this.authPhrase);
         credentialJson.put("PRIV_PHRASE", this.privPhrase);
         credentialJson.put("AUTH_PROTOCOL", this.authProtocol);
         credentialJson.put("PRIV_PROTOCOL", this.privProtocol);
      }

      return credentialJson;
   }
}

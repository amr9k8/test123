package com.zoho.waf.api;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.AuthenticationRule;
import com.zoho.waf.api.protection.AuthorizationRule;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.api.resourceaccess.AppAPIResourceAccess;
import com.zoho.waf.api.resourceaccess.DBResourceAccess;
import com.zoho.waf.api.resourceaccess.DiskFileResourceAccess;
import com.zoho.waf.api.resourceaccess.ResourceAccessCollection;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFAppAPI implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(WAFAppAPI.class.getName());
   public static final String APP_API_AUTO_ID = "APP_API_AUTO_ID";
   public static final String NAME = "NAME";
   public static final String PROTOCOL = "PROTOCOL";
   public static final String RESOURCE_ACCESS_DISCOVERY_ENABLED = "RESOURCE_ACCESS_DISCOVERY_ENABLED";
   public static final String RESOURCE_ACCESS = "RESOURCE_ACCESS";
   public static final String AUTHENTICATION_RULE_NAME = "AUTHENTICATION_RULE_NAME";
   public static final String AUTHORIZATION_RULE_NAME = "AUTHORIZATION_RULE_NAME";
   public static final String AUTHENTICATION = "AUTHENTICATION";
   public static final String AUTHORIZATION = "AUTHORIZATION";
   public static final String REMOTE_IP = "REMOTE_IP";
   public static final String LAST_DISCOVERED_TIME = "LAST_DISCOVERED_TIME";
   public static final String FEATURE = "FEATURE";
   public static final String OPERATION = "OPERATION";
   protected final WAFApp app;
   protected String name;
   private APIDefinition.PROTOCOL protocol;
   private long apiAutoId = -1L;
   private AuthenticationRule authenticationRule;
   private String authenticationRuleName;
   private AuthorizationRule authorizationRule;
   private String authorizationRuleName;
   private String feature;
   private String operation;
   private long lastDiscoveredTime = -1L;
   protected boolean resourceAccessDiscoveryEnabled = true;
   protected ResourceAccessCollection<DBResourceAccess> dbResourceAccesses;
   protected ResourceAccessCollection<DiskFileResourceAccess> diskFileResourceAccesses;
   protected ResourceAccessCollection<AppAPIResourceAccess> appAPIResourceAccesses;

   public WAFAppAPI(WAFApp app, APIDefinition.PROTOCOL protocol, String name) {
      this.app = app;
      this.protocol = protocol;
      this.name = name;
   }

   public WAFAppAPI(WAFApp app, DataFormat data) throws RuleException, APIException {
      this.app = app;
      this.name = data.getString("NAME");
      String protocolAsString = data.getString("PROTOCOL");
      this.protocol = APIDefinition.PROTOCOL.valueOf(StringUtil.toUpperCase(protocolAsString));
      this.initResourceAccess(data);
      this.initProtectionRule(data);
      this.feature = data.getString("FEATURE");
      this.operation = data.getString("OPERATION");
      this.apiAutoId = WAFCommonUtil.toLong(data.get("APP_API_AUTO_ID"));
      this.lastDiscoveredTime = WAFCommonUtil.toLong(data.get("LAST_DISCOVERED_TIME"));
   }

   public WAFAppAPI(WAFApp app, APIDefinition.PROTOCOL protocol, APIDefinition apiDefinition) {
      this.app = app;
      this.protocol = protocol;
      this.resourceAccessDiscoveryEnabled = false;
   }

   private void initResourceAccess(DataFormat data) {
      Object resourceAccessDiscoveryEnabled = data.get("RESOURCE_ACCESS_DISCOVERY_ENABLED");
      if (resourceAccessDiscoveryEnabled != null) {
         this.resourceAccessDiscoveryEnabled = resourceAccessDiscoveryEnabled instanceof Boolean
            ? (Boolean)resourceAccessDiscoveryEnabled
            : Boolean.parseBoolean((String)resourceAccessDiscoveryEnabled);
      }
   }

   protected void initProtectionRule(DataFormat data) throws APIException, RuleException {
      this.authenticationRuleName = data.getString("AUTHENTICATION");
      this.setAuthenticationRule((AuthenticationRule)this.getAPIProtectionRule(this.authenticationRuleName));
      this.authorizationRuleName = data.getString("AUTHORIZATION");
      this.setAuthorizationRule((AuthorizationRule)this.getAPIProtectionRule(this.authorizationRuleName));
   }

   protected HttpAPIProtectionRule getAPIProtectionRule(String protectionRuleName) throws APIException {
      if (protectionRuleName == null) {
         return null;
      } else {
         HttpAPIProtectionRule httpAPIProtectionRule = this.app.getAppOrDefaultAPIProtectionRule(protectionRuleName);
         if (httpAPIProtectionRule == null) {
            LOGGER.log(Level.SEVERE, "protection rule with name : {0} not found in app", protectionRuleName);
         }

         return httpAPIProtectionRule;
      }
   }

   public long getAPIId() {
      return this.apiAutoId;
   }

   public String getName() {
      return this.name;
   }

   public APIDefinition.PROTOCOL getProtocol() {
      return this.protocol;
   }

   public String getProtocolAsString() {
      return this.protocol.name();
   }

   public boolean isResourceAccessDiscoveryEnabled() {
      return this.resourceAccessDiscoveryEnabled;
   }

   public long getLastDiscoveredTime() {
      return this.lastDiscoveredTime;
   }

   public void setLastDiscoveredTime(long discoveredTime) {
      this.lastDiscoveredTime = discoveredTime;
   }

   public void setDBResourceAccesses(ResourceAccessCollection<DBResourceAccess> dbResourceAccesses) {
      this.dbResourceAccesses = dbResourceAccesses;
   }

   public void addDBResourceAccess(DBResourceAccess dbAccess) {
      if (this.dbResourceAccesses == null) {
         this.dbResourceAccesses = new ResourceAccessCollection<>(AppResource.RESOURCE_TYPE.DB);
      }

      this.dbResourceAccesses.add(dbAccess);
   }

   public ResourceAccessCollection<DBResourceAccess> getDBResourceAccesses() {
      return this.dbResourceAccesses;
   }

   public void setDiskFileResourceAccesses(ResourceAccessCollection<DiskFileResourceAccess> diskFileResourceAccesses) {
      this.diskFileResourceAccesses = diskFileResourceAccesses;
   }

   public void addDiskFileResourceAccess(DiskFileResourceAccess diskFileAccess) {
      if (this.diskFileResourceAccesses == null) {
         this.diskFileResourceAccesses = new ResourceAccessCollection<>(AppResource.RESOURCE_TYPE.FILE);
      }

      this.diskFileResourceAccesses.add(diskFileAccess);
   }

   public ResourceAccessCollection<DiskFileResourceAccess> getDiskFileResourceAccesses() {
      return this.diskFileResourceAccesses;
   }

   public void setAppAPIResourceAccesses(ResourceAccessCollection<AppAPIResourceAccess> appAPIResourceAccesses) {
      this.appAPIResourceAccesses = appAPIResourceAccesses;
   }

   public void addAppAPIResourceAccesss(AppAPIResourceAccess appAPIResourceAccess) {
      if (this.appAPIResourceAccesses == null) {
         this.appAPIResourceAccesses = new ResourceAccessCollection<>(AppResource.RESOURCE_TYPE.API);
      }

      this.appAPIResourceAccesses.add(appAPIResourceAccess);
   }

   public ResourceAccessCollection<AppAPIResourceAccess> getAppAPIResourceAccesses() {
      return this.appAPIResourceAccesses;
   }

   public AuthenticationRule getAuthenticationRule() {
      return this.authenticationRule;
   }

   public AuthorizationRule getAuthorizationRule() {
      return this.authorizationRule;
   }

   private void setAuthenticationRule(AuthenticationRule authenticationRule) {
      this.authenticationRule = authenticationRule;
   }

   private void setAuthorizationRule(AuthorizationRule authorizationRule) {
      this.authorizationRule = authorizationRule;
   }

   public String getAuthenticationRuleName() {
      return this.authenticationRuleName;
   }

   public String getAuthorizationRuleName() {
      return this.authorizationRuleName;
   }

   public String getFeature() {
      return this.feature;
   }

   public String getOperation() {
      return this.operation;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getAPIId() != -1L) {
         data.put("APP_API_AUTO_ID", this.getAPIId());
      }

      data.put("NAME", this.getName());
      data.put("PROTOCOL", this.getProtocol().name());
      if (this.isResourceAccessDiscoveryEnabled()) {
         data.put("RESOURCE_ACCESS_DISCOVERY_ENABLED", this.isResourceAccessDiscoveryEnabled());
      }

      if (this.authenticationRuleName != null) {
         data.put("AUTHENTICATION_RULE_NAME", this.getAuthenticationRuleName());
      }

      if (this.authorizationRuleName != null) {
         data.put("AUTHORIZATION_RULE_NAME", this.getAuthorizationRuleName());
      }

      if (this.getFeature() != null) {
         data.put("FEATURE", this.getFeature());
      }

      if (this.getOperation() != null) {
         data.put("OPERATION", this.getOperation());
      }

      if (this.getLastDiscoveredTime() != -1L) {
         data.put("LAST_DISCOVERED_TIME", this.getLastDiscoveredTime());
      }

      return data;
   }

   public static WAFAppAPI getInstance(WAFApp app, DataFormat ro) throws RuleException, APIException {
      String protocolAsString = ro.getString("PROTOCOL");
      if (protocolAsString != null) {
         APIDefinition.PROTOCOL protocol = APIDefinition.PROTOCOL.valueOf(StringUtil.toUpperCase(protocolAsString));
         return getInstance(app, protocol, ro);
      } else {
         LOGGER.log(Level.SEVERE, "Protocol not found for API: {0}", ro.getOriginal());
         throw new APIException(APIErrorCode.INVALID_PROTOCOL);
      }
   }

   private static WAFAppAPI getInstance(WAFApp app, APIDefinition.PROTOCOL protocol, DataFormat ro) throws RuleException, APIException {
      switch (protocol) {
         case HTTP:
            return new WAFAppHttpAPI(app, ro);
         default:
            return new WAFAppAPI(app, ro);
      }
   }
}

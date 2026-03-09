package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.ip.WAFIPGroup;
import com.zoho.waf.agent.location.WAFCountryLocation;
import com.zoho.waf.agent.location.WAFLocation;
import com.zoho.waf.agent.location.WAFWorkLocation;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicy;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyStore;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.pii.PIICategory;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class WAFPortal {
   private static final Logger LOGGER = Logger.getLogger(WAFPortal.class.getName());
   public static final String PORTAL_ID = "PORTAL_ID";
   public static final String CONFIGURATION = "CONFIGURATION";
   private static final String REGEX = "REGEX";
   public static final String PIICATEGORY = "PIICATEGORY";
   public static final String PORTAL_IP_CONFIGURATION = "PORTAL_IP_CONFIGURATION";
   public static final String PORTALFIREWALL_IP_CONFIGURATION = "PORTAL_FIREWALL_IP_CONFIGURATION";
   public static final String PORTAL_IP_GROUP = "PORTAL_IP_GROUP";
   public static final String PORTAL_USER_THREAT_ACTOR = "PORTAL_USER_THREAT_ACTOR";
   public static final String PORTAL_LOCATION = "PORTAL_LOCATION";
   public static final String UNSAFE_IP = "UNSAFE_IP";
   public static final String SAFE_IP = "SAFE_IP";
   public static final String PORTAL_PROTECTION_POLICY = "PORTAL_PROTECTION_POLICY";
   private String portalID;
   private Map<String, WAFConfiguration> portalConfiguration;
   private Map<String, WAFRegex> portalRegex;
   private List<PIICategory> piiCategories;
   private Map<Long, WAFIPGroup> ipGroupMap;
   private Map<String, WAFLocation> portalLocations;
   private WAFUserThreatActorMap userThreatActorMap;
   private WAFProtectionPolicyStore portalProtectionPolicies;

   public WAFPortal(String id) {
      this.portalID = id;
   }

   public WAFPortal(DataFormat data) throws WAFAgentException {
      this.portalID = data.getString("PORTAL_ID");
      this.initPortalConfiguration(data.getAllChildAsFormat("CONFIGURATION"));
      this.initPortalRegex(data.getAllChildAsFormat("REGEX"));
      this.initPIICategories(data.getAllChildAsFormat("PIICATEGORY"));
      this.initPortalIPGroup(data.getAllChildAsFormat("PORTAL_IP_GROUP"));
      this.initPortalUserThreatActor(data.getAllChildAsFormat("PORTAL_USER_THREAT_ACTOR"));
      this.initPortalProtectionPolicy(data.getAllChildAsFormat("PORTAL_PROTECTION_POLICY"));
      this.initPortalLocation(data.getAllChildAsFormat("PORTAL_LOCATION"));
   }

   private void initPortalConfiguration(Collection<DataFormat> portalConfig) {
      if (portalConfig != null && !portalConfig.isEmpty()) {
         this.portalConfiguration = new HashMap<>();

         for (DataFormat confRO : portalConfig) {
            WAFConfiguration config = new WAFConfiguration(confRO);
            this.portalConfiguration.put(config.getName(), config);
         }
      }
   }

   private void initPortalRegex(Collection<DataFormat> portalRegex) {
      if (portalRegex != null && !portalRegex.isEmpty()) {
         this.portalRegex = new HashMap<>();

         for (DataFormat regexRO : portalRegex) {
            WAFRegex regex = new WAFRegex(regexRO);
            this.portalRegex.put(regex.getName(), regex);
         }
      }
   }

   private void initPIICategories(Collection<DataFormat> piiCategoriesData) throws WAFAgentException {
      if (piiCategoriesData != null) {
         this.piiCategories = new ArrayList<>();

         for (DataFormat piiCategoryData : piiCategoriesData) {
            try {
               this.piiCategories.add(new PIICategory(piiCategoryData));
            } catch (PIIException var5) {
               throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PII_TYPES_INITIALIZATION_FAILED, var5);
            }
         }
      }
   }

   private void initPortalIPGroup(Collection<DataFormat> ipGroup) throws WAFAgentException {
      if (ipGroup != null && !ipGroup.isEmpty()) {
         for (DataFormat ipGroupData : ipGroup) {
            WAFIPGroup ipGroupObj = new WAFIPGroup(ipGroupData);
            if (this.ipGroupMap == null) {
               this.ipGroupMap = new HashMap<>();
            }

            this.ipGroupMap.put(ipGroupObj.getIPGroupID(), ipGroupObj);
         }
      }
   }

   private void initPortalUserThreatActor(Collection<DataFormat> userThreatActorConfig) throws WAFAgentException {
      if (userThreatActorConfig != null && !userThreatActorConfig.isEmpty()) {
         this.userThreatActorMap = new WAFUserThreatActorMap();
         this.userThreatActorMap.init(userThreatActorConfig);
      }
   }

   private void initPortalLocation(Collection<DataFormat> portalLocationConfig) {
      if (portalLocationConfig != null && !portalLocationConfig.isEmpty()) {
         this.portalLocations = new HashMap<>();

         for (DataFormat portalLocationData : portalLocationConfig) {
            WAFLocation location = null;
            int type = WAFCommonUtil.toInt(portalLocationData.get("TYPE"));
            WAFLocation.LOCATION_TYPE locationType = WAFLocation.LOCATION_TYPE.values()[type];
            switch (locationType) {
               case LOCATION:
                  location = new WAFLocation(portalLocationData);
                  break;
               case COUNTRY_LOCATION:
                  location = new WAFCountryLocation(portalLocationData);
                  break;
               case WORK_LOCATION:
                  location = new WAFWorkLocation(portalLocationData);
            }

            this.portalLocations.put(location.getName(), location);
         }
      }
   }

   private void initPortalProtectionPolicy(Collection<DataFormat> protectionPolciesData) throws WAFAgentException {
      if (protectionPolciesData != null && !protectionPolciesData.isEmpty()) {
         this.portalProtectionPolicies = new WAFProtectionPolicyStore();

         for (DataFormat data : protectionPolciesData) {
            try {
               this.portalProtectionPolicies.add(WAFProtectionPolicy.getInstance(data));
            } catch (RuleException var5) {
               LOGGER.log(
                  Level.SEVERE,
                  "Portal Protection Policy {0} with id {1} initialization failed while loading from cache or on full fetch, due to exception : {2}, logging the exception and ingnoring the policy",
                  new Object[]{data.getString("NAME"), String.valueOf(data.get("POLICY_AUTO_ID")), var5.getMessage()}
               );
            }
         }
      }
   }

   public String getPortalID() {
      return this.portalID;
   }

   Map<String, WAFConfiguration> getConfiguration() {
      return this.portalConfiguration;
   }

   WAFConfiguration getConfiguration(String configName) {
      return this.portalConfiguration != null ? this.portalConfiguration.get(configName) : null;
   }

   void setPortalRegex(Map<String, WAFRegex> portalRegex) {
      this.portalRegex = portalRegex;
   }

   Pattern getPortalRegex(String regexName) {
      return this.portalRegex != null && this.portalRegex.get(regexName) != null ? this.portalRegex.get(regexName).getCompiledPattern() : null;
   }

   Map<Long, WAFIPGroup> getPortalIPGroupMap() {
      return this.ipGroupMap;
   }

   WAFUserThreatActorMap getPortalUserThreatActorMap() {
      return this.userThreatActorMap;
   }

   public Map<String, WAFLocation> getPortalLocation() {
      return this.portalLocations;
   }

   void setPortalIPGroupMap(Map<Long, WAFIPGroup> ipGroupMap) {
      this.ipGroupMap = ipGroupMap;
   }

   void setPortalUserThreatActorMap(WAFUserThreatActorMap userThreatActorMap) {
      this.userThreatActorMap = userThreatActorMap;
   }

   WAFUserThreatActor getUserThreatActor(long userID) {
      return this.userThreatActorMap != null ? this.userThreatActorMap.getUserThreatActor(userID) : null;
   }

   public Boolean ipGroupContains(long groupID, IP ip) {
      if (this.ipGroupMap != null) {
         WAFIPGroup ipGroup = this.ipGroupMap.get(groupID);
         if (ipGroup != null) {
            Boolean result = ipGroup.contains(ip);
            if (result != null) {
               return result;
            }

            LOGGER.log(Level.SEVERE, "No ips exist in group with id : {0}", String.valueOf(groupID));
            return null;
         }
      }

      LOGGER.log(Level.SEVERE, "{0} id : {1}", new Object[]{WAFAgentException.WAFAgentErrorCode.IP_GROUP_DOES_NOT_EXIST.toString(), String.valueOf(groupID)});
      return null;
   }

   public boolean hasGroup(long groupID) {
      return this.ipGroupMap != null ? this.ipGroupMap.containsKey(groupID) : false;
   }

   public PIIType getPIIType(String piiTypeName) {
      if (this.piiCategories != null) {
         for (PIICategory piiCategory : this.piiCategories) {
            PIIType piiType = piiCategory.getPIITypes().get(piiTypeName);
            if (piiType != null) {
               return piiType;
            }
         }
      }

      return null;
   }

   public List<WAFProtectionPolicy> getProtectionPolicy(WAFProtectionPolicy.PROTECTION_POLICY_TYPE type) {
      if (this.portalProtectionPolicies == null) {
         return null;
      } else {
         List<WAFProtectionPolicy> policies = this.portalProtectionPolicies.getPolicies(type);
         return policies == null ? null : Collections.unmodifiableList(policies);
      }
   }

   void setConfiguration(Map<String, WAFConfiguration> portalConfiguration) {
      this.portalConfiguration = portalConfiguration;
   }

   void setPortalLocation(Map<String, WAFLocation> location) {
      this.portalLocations = location;
   }

   void setPortalProtectionPolicy(WAFProtectionPolicyStore protectionPolicies) {
      this.portalProtectionPolicies = protectionPolicies;
   }

   public DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      if (this.portalID != null) {
         data.put("PORTAL_ID", this.portalID);
      }

      if (this.portalConfiguration != null) {
         Collection<DataFormat> configurationDataCollection = new ArrayList<>(this.portalConfiguration.size());

         for (WAFConfiguration appConfiguration : this.portalConfiguration.values()) {
            DataFormat configurationData = appConfiguration.getData(format);
            configurationDataCollection.add(configurationData);
         }

         data.putChildViaFormat("CONFIGURATION", configurationDataCollection);
      }

      if (this.portalRegex != null) {
         Collection<DataFormat> appRegexDataCollection = new ArrayList<>(this.portalRegex.size());

         for (WAFRegex regex : this.portalRegex.values()) {
            DataFormat regexData = regex.getData(format);
            appRegexDataCollection.add(regexData);
         }

         data.putChildViaFormat("REGEX", appRegexDataCollection);
      }

      if (this.piiCategories != null) {
         Collection<DataFormat> piiCategoriesData = new ArrayList<>();

         for (PIICategory piiCategory : this.piiCategories) {
            piiCategoriesData.add(piiCategory.getData(format));
         }

         data.putChildViaFormat("PIICATEGORY", piiCategoriesData);
      }

      if (this.ipGroupMap != null) {
         Collection<DataFormat> portalIPGroup = new ArrayList<>();

         for (WAFIPGroup ipGroup : this.ipGroupMap.values()) {
            portalIPGroup.add(ipGroup.getData(format));
         }

         data.putChildViaFormat("PORTAL_IP_GROUP", portalIPGroup);
      }

      if (this.userThreatActorMap != null) {
         Collection<DataFormat> portalUserThreatActors = new ArrayList<>();

         for (WAFUserThreatActor userThreatActor : this.userThreatActorMap.getUserThreatActorMap().values()) {
            portalUserThreatActors.add(userThreatActor.getData(format));
         }

         data.putChildViaFormat("PORTAL_USER_THREAT_ACTOR", portalUserThreatActors);
      }

      if (this.portalLocations != null) {
         Collection<DataFormat> portalLocation = new ArrayList<>();

         for (WAFLocation location : this.portalLocations.values()) {
            portalLocation.add(location.getData(format));
         }

         data.putChildViaFormat("PORTAL_LOCATION", portalLocation);
      }

      if (this.portalProtectionPolicies != null) {
         data.putChildViaFormat("PORTAL_PROTECTION_POLICY", this.portalProtectionPolicies.getData(format));
      }

      return data;
   }
}

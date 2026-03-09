package com.zoho.waf.internal;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.listener.ConfigType;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.http.WAFAppHttpAPIConfiguration;
import com.zoho.waf.plugin.servlet.SecurityXML;
import com.zoho.waf.util.ExecutionTimer;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.FilterConfig;
import org.json.JSONArray;
import org.json.JSONObject;

public class WAFAgentV0 {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentV0.class.getName());
   private static final String URL_RULE_CLASS = "com.adventnet.iam.security.URLRule";
   private static final String ACTION_RULE_CLASS = "com.adventnet.iam.security.ActionRule";
   private static WAFAgentV0 oldAgent;
   private static String oldConfigInitializerClass = "com.adventnet.iam.security.SecurityFilterProperties";
   private WAFAgentProxy agentProxy;
   private String contextPath;
   private Object sfpConfigInstance;
   public boolean enableSecurityXMLPush = false;
   private JSONArray fileHashArray = new JSONArray();
   private Map<String, SecurityXML> xmlFilesAsObject = new HashMap<>();
   private List<File> securityFiles = new ArrayList<>();
   private static List<String> defaultconfigFiles = null;
   public static final String HOME_DIR = System.getProperty("user.home") + File.separator + "appsense";
   public static final String FWRULES_FILE = HOME_DIR + File.separator + "appfirewallrules.json";
   public static final String FWRULES_TMPFILE = HOME_DIR + File.separator + "appfirewallrules.tmp";
   public static final String PROPERTY_FILE_NAME = "security-wafproperties.xml";
   public static final String PROPERTY_FILE = HOME_DIR + File.separator + "security-wafproperties.xml";
   public static final String PROPERTY_TMPFILE = HOME_DIR + File.separator + "security-wafproperties.tmp";
   public static final String INVENTORY_FILE = HOME_DIR + File.separator + "inventory.json";
   public static final String INVENTORY_TMPFILE = HOME_DIR + File.separator + "inventory.tmp";

   public static WAFAgentV0 getInstance(WAFAgentProxy agentProxy, String contextPath, Object sfpConfigInstance) {
      oldAgent = new WAFAgentV0();
      oldAgent.agentProxy = agentProxy;
      oldAgent.contextPath = contextPath;
      oldAgent.sfpConfigInstance = sfpConfigInstance;
      return oldAgent;
   }

   public static WAFAgentV0 getInstance(WAFAgentProxy agentProxy, FilterConfig filterConfig) throws Exception {
      oldAgent = new WAFAgentV0();
      oldAgent.agentProxy = agentProxy;
      oldAgent.initOldWAFAgent(filterConfig);
      return oldAgent;
   }

   private void initOldWAFAgent(FilterConfig filterConfig) throws Exception {
      String filePath = filterConfig.getInitParameter("agentv0-config-file");
      if (filePath != null) {
         this.contextPath = filterConfig.getServletContext().getRealPath("");
         Class<?> oldWAFConfigClass = Class.forName(oldConfigInitializerClass);
         this.sfpConfigInstance = oldWAFConfigClass.getMethod("initForWAFNG", FilterConfig.class).invoke(null, filterConfig);
      }
   }

   public boolean isInitialised() {
      return this.sfpConfigInstance != null;
   }

   public Object getConfigInstance() {
      return this.sfpConfigInstance;
   }

   public String getContextPath() {
      return this.contextPath;
   }

   public boolean isEnableSecurityXMLPush() {
      return this.enableSecurityXMLPush;
   }

   public void setEnableSecurityXMLPush(boolean value) {
      this.enableSecurityXMLPush = value;
   }

   public void setSecurityFiles(List<File> secFile, List<String> configFile) {
      if (defaultconfigFiles == null) {
         defaultconfigFiles = configFile;
      }

      if (this.securityFiles.size() == 0) {
         this.securityFiles = secFile;
      }
   }

   public void generateXMLHash() {
      if (this.securityFiles.size() > 0) {
         if (this.isEnableSecurityXMLPush() && this.fileHashArray.length() == 0) {
            ExecutionTimer timer = ExecutionTimer.startInstance();

            for (File file : this.securityFiles) {
               String fileName = file.getName();
               if (!defaultconfigFiles.contains(fileName)) {
                  this.setxmlFilesAsObject(file);
               }
            }

            LOGGER.log(
               Level.WARNING,
               "Security xml , File Hash Array Time taken   : {0} , No of Files :  {1} ",
               new Object[]{timer.getExecutionTime(), this.securityFiles.size()}
            );
         }
      } else {
         LOGGER.log(Level.WARNING, "Unable generate security xml file hash array , No files found ");
      }
   }

   public void setxmlFilesAsObject(File file) {
      SecurityXML xml = new SecurityXML(file.getName(), file);
      this.xmlFilesAsObject.put(xml.getHash(), xml);
      this.fileHashArray.put(xml.toJSONObject());
   }

   public JSONArray getFileHashArray() {
      if (this.fileHashArray.length() == 0) {
         this.generateXMLHash();
      }

      return this.fileHashArray;
   }

   public Map<String, SecurityXML> getXmlFilesAsObject() {
      return this.xmlFilesAsObject;
   }

   public void handleNotification(ConfigType configType, JSONObject data) {
   }

   public void initHttpAPIConfiguration(WAFAppHttpAPIConfiguration httpAPIConfiguration) throws WAFAgentException {
      Set<WAFAppHttpAPI> buildAPIs = new HashSet<>();

      for (Object urlRule : this.getURLRules()) {
         for (Object actionRule : this.getActionRules(urlRule)) {
            WAFAppHttpAPI buildAPI = this.newHttpAPI(urlRule, actionRule);
            WAFAppHttpAPI storedHttpAPI = httpAPIConfiguration.getAPI(buildAPI);
            if (storedHttpAPI != null) {
               this.setHttpAPI(actionRule, storedHttpAPI);
               buildAPIs.add(storedHttpAPI);
            }
         }
      }

      if (!buildAPIs.isEmpty()) {
         LOGGER.log(Level.SEVERE, "APIs are mappend to ActionRules: {0}", this.getLoggableFormat(buildAPIs));
      }
   }

   public void reInitHttpAPIConfiguration(WAFAppHttpAPIConfiguration httpAPIConfiguration) throws WAFAgentException {
      for (Object urlRule : this.getURLRules()) {
         for (Object actionRule : this.getActionRules(urlRule)) {
            WAFAppHttpAPI buildAPI = this.newHttpAPI(urlRule, actionRule);
            WAFAppHttpAPI storedHttpAPI = httpAPIConfiguration.getAPI(buildAPI);
            this.setHttpAPI(actionRule, storedHttpAPI);
         }
      }
   }

   void setAppAPI(WAFAppHttpAPI api) throws WAFAgentException {
      Object actionRule = this.getActionRuleByAppAPI(api);
      if (actionRule != null) {
         this.setHttpAPI(actionRule, api);
      }
   }

   void removeAppAPI(WAFAppHttpAPI api) throws WAFAgentException {
      Object actionRule = this.getActionRuleByAppAPI(api);
      if (actionRule != null) {
         this.setHttpAPI(actionRule, null);
      }
   }

   private Object getActionRuleByAppAPI(WAFAppHttpAPI api) throws WAFAgentException {
      for (Object urlRule : this.getURLRules()) {
         for (Object actionRule : this.getActionRules(urlRule)) {
            WAFAppHttpAPI actionRuleAsAPI = this.newHttpAPI(urlRule, actionRule);
            if (this.httpAPIAreEquals(api, actionRuleAsAPI)) {
               return actionRule;
            }
         }
      }

      return null;
   }

   private boolean httpAPIAreEquals(WAFAppHttpAPI from, WAFAppHttpAPI to) {
      return from.getPath().equals(to.getPath())
         && from.getMethod().equals(to.getMethod())
         && from.getActionParamName().equals(to.getActionParamName())
         && from.getActionParamValue().equals(to.getActionParamValue());
   }

   private Collection<Object> getURLRules() throws WAFAgentException {
      try {
         Class<?> oldWAFConfigClass = Class.forName(oldConfigInitializerClass);
         return (Collection<Object>)oldWAFConfigClass.getMethod("getAllURLRule").invoke(this.sfpConfigInstance);
      } catch (ReflectiveOperationException var2) {
         LOGGER.log(Level.SEVERE, "Getting All URL Rules from SecurityFilterProperties failed with exception. Exception: {0}", var2.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_V0_INITIALISATION_FAILED, var2);
      }
   }

   private Collection<Object> getActionRules(Object urlRule) throws WAFAgentException {
      try {
         Class<?> urlRuleClass = Class.forName("com.adventnet.iam.security.URLRule");
         return (Collection<Object>)urlRuleClass.getMethod("getAllActionRule").invoke(urlRule);
      } catch (ReflectiveOperationException var3) {
         LOGGER.log(
            Level.SEVERE, "Getting All Action Rules from URLRule \"{0}\" failed with exception. Exception: {1}", new Object[]{urlRule, var3.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_V0_INITIALISATION_FAILED, var3);
      }
   }

   private void setHttpAPI(Object actionRule, WAFAppHttpAPI storedHttpAPI) throws WAFAgentException {
      try {
         Class<?> actionRuleClass = Class.forName("com.adventnet.iam.security.ActionRule");
         actionRuleClass.getMethod("setAppHttpAPI", WAFAppHttpAPI.class).invoke(actionRule, storedHttpAPI);
      } catch (ReflectiveOperationException var4) {
         LOGGER.log(
            Level.SEVERE,
            "Setting HttpAPI \"{0}\" into the Action Rule \"{1}\" failed with exception. Exception: {2}",
            new Object[]{this.getLoggableFormat(storedHttpAPI), actionRule, var4.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_V0_INITIALISATION_FAILED, var4);
      }
   }

   private WAFAppHttpAPI newHttpAPI(Object urlRule, Object actionRule) throws WAFAgentException {
      try {
         Class<?> urlRuleClass = Class.forName("com.adventnet.iam.security.URLRule");
         Class<?> actionRuleClass = Class.forName("com.adventnet.iam.security.ActionRule");
         String path = (String)urlRuleClass.getMethod("getUrl").invoke(urlRule);
         String method = (String)actionRuleClass.getMethod("getMethod").invoke(actionRule);
         String name = method + ":" + path;
         String operationParamName = (String)urlRuleClass.getMethod("getActionParamName").invoke(urlRule);
         String operationParamValue = (String)actionRuleClass.getMethod("getOperationValue").invoke(actionRule);
         if ((operationParamName != null || operationParamValue != null) && (operationParamName == null || operationParamValue != null)) {
            if (operationParamName == null) {
               operationParamName = "__Z_WAF_ACTION_PARAM__";
               name = name + "?operationValue=" + operationParamValue;
            } else {
               name = name + "?" + operationParamName + "=" + operationParamValue;
            }
         } else {
            operationParamName = "__Z_WAF_ACTION_PARAM__";
            operationParamValue = "__Z_WAF_ACTION_PARAM__";
         }

         WAFAppHttpAPI httpAPI = new WAFAppHttpAPI(this.agentProxy.getWAFApp(), name, path, method);
         httpAPI.setActionParamName(operationParamName);
         httpAPI.setActionParamValue(operationParamValue);
         return httpAPI;
      } catch (ReflectiveOperationException var11) {
         LOGGER.log(
            Level.SEVERE,
            "URL Rule \"{0}\" and Action Rule \"{1}\" to HttpAPI transform failed with exception. Exception: {2}",
            new Object[]{urlRule, actionRule, actionRule, var11.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_V0_INITIALISATION_FAILED, var11);
      }
   }

   private String getLoggableFormat(Collection<WAFAppHttpAPI> apis) {
      String str = "";

      for (WAFAppHttpAPI appHttpAPI : apis) {
         str = str + "\n" + this.getLoggableFormat(appHttpAPI);
      }

      return str;
   }

   private String getLoggableFormat(WAFAppHttpAPI appHttpAPI) {
      String str = "Path : \"" + appHttpAPI.getPath() + "\" Method :\"" + appHttpAPI.getMethod() + "\"";
      if (appHttpAPI.getActionParamName() != "__Z_WAF_ACTION_PARAM__" && appHttpAPI.getActionParamValue() != "__Z_WAF_ACTION_PARAM__") {
         str = str + " Action : \"" + appHttpAPI.getActionParamName() + "=" + appHttpAPI.getActionParamValue() + "\"";
      }

      return str;
   }
}

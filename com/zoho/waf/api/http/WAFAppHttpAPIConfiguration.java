package com.zoho.waf.api.http;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.pathparam.APIDiscoveryException;
import com.zoho.waf.api.pathparam.APILearnResult;
import com.zoho.waf.api.pathparam.PathResourceConfiguration;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.util.StringUtil;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class WAFAppHttpAPIConfiguration extends WAFAppAPIConfiguration {
   private static final Logger LOGGER = Logger.getLogger(WAFAppHttpAPIConfiguration.class.getName());
   protected Map<String, Map<String, Table<String, String, WAFAppHttpAPI>>> apiMapping;
   protected Map<String, Pattern> patternMapping = new LinkedHashMap<>();
   private PathResourceConfiguration pathResourceConfiguration = null;

   public WAFAppHttpAPIConfiguration(WAFAgentProxy agentProxy) {
      super(agentProxy);
      this.pathResourceConfiguration = new PathResourceConfiguration(agentProxy);
   }

   @Override
   public void addAPI(WAFAppAPI api) throws APIException {
      this.addAPI((WAFAppHttpAPI)api);
   }

   public void addAPI(WAFAppHttpAPI api) throws APIException {
      super.addAPI(api);
      WAFAppHttpAPI existingAPI = this.getAPI(api);
      if (existingAPI != null) {
         LOGGER.log(
            Level.WARNING,
            "App API: {0} with path: {1} and method: {2} already Initialized by App API: {1} so Duplicate API Initialization is not allowed",
            new Object[]{api.getName(), api.getPath(), api.getMethod(), existingAPI.getName()}
         );
         throw new APIException(APIErrorCode.DUPLICATE_APP_API);
      } else {
         String configPath = api.getPath();
         if (api.isPathPattern()) {
            configPath = api.getPathPattern().pattern();
         }

         String configMethod = api.getMethod();
         String actionParamName = api.getActionParamName();
         String actionParamValue = api.getActionParamValue();
         if (this.apiMapping == null) {
            this.apiMapping = new LinkedHashMap<>();
         }

         Map<String, Table<String, String, WAFAppHttpAPI>> pathMap = this.apiMapping.get(configPath);
         if (pathMap == null) {
            pathMap = new HashMap<>();
         }

         if (api.getPathParamMap() == null) {
            this.add(configPath, api.getPathPattern(), pathMap);
         } else {
            this.add(configPath, api, pathMap);
         }

         Table<String, String, WAFAppHttpAPI> methodMap = pathMap.get(configMethod);
         if (methodMap == null) {
            methodMap = HashBasedTable.create();
            pathMap.put(configMethod, methodMap);
         }

         methodMap.put(actionParamName, actionParamValue, api);
      }
   }

   public Map<String, Table<String, String, WAFAppHttpAPI>> add(String key, Map<String, Table<String, String, WAFAppHttpAPI>> value) {
      return this.apiMapping.put(key, value);
   }

   public Map<String, Table<String, String, WAFAppHttpAPI>> add(String key, Pattern pattern, Map<String, Table<String, String, WAFAppHttpAPI>> value) {
      if (pattern != null) {
         this.patternMapping.put(key, pattern);
      }

      return this.add(key, value);
   }

   public Map<String, Table<String, String, WAFAppHttpAPI>> add(String key, WAFAppHttpAPI api, Map<String, Table<String, String, WAFAppHttpAPI>> value) throws APIException {
      if (api.getPathParamMap() != null && api.getPathParamMap().size() > 0) {
         try {
            this.pathResourceConfiguration.addPathParamResource(api);
         } catch (APIDiscoveryException var5) {
            LOGGER.log(
               Level.SEVERE, "API add failed for path {0} and method {1} due to exception {2}", new Object[]{api.getPath(), api.getMethod(), var5.getMessage()}
            );
            throw new APIException(APIErrorCode.INVALID_PATH_PARAM, var5);
         }
      }

      return this.add(key, value);
   }

   @Override
   public void removeAPI(WAFAppAPI api) {
      super.removeAPI(api);
      this.removeAPI((WAFAppHttpAPI)api);
   }

   public void removeAPI(WAFAppHttpAPI api) {
      String inputPath = api.getPath();
      String inputMethod = api.getMethod();
      String opParamName = api.getActionParamName();
      String opParamValue = api.getActionParamValue();
      Map<String, Table<String, String, WAFAppHttpAPI>> pathMap = this.apiMapping.get(inputPath);
      if (pathMap != null) {
         Table<String, String, WAFAppHttpAPI> methodMap = pathMap.get(inputMethod);
         if (methodMap != null) {
            methodMap.remove(opParamName, opParamValue);
         }

         if (methodMap.isEmpty()) {
            pathMap.remove(inputMethod);
         }

         if (pathMap.isEmpty()) {
            this.apiMapping.remove(inputPath);
            this.patternMapping.remove(inputPath);
         }
      }
   }

   @Override
   public WAFAppAPI getAPI(WAFAppAPI api) {
      return this.getAPI((WAFAppHttpAPI)api);
   }

   public WAFAppHttpAPI getAPI(WAFAppHttpAPI api) {
      if (this.apiMapping == null) {
         return null;
      } else {
         String inputPath = api.getPath();
         String inputMethod = api.getMethod();
         String opParamName = api.getActionParamName();
         String opParamValue = api.getActionParamValue();
         Map<String, Table<String, String, WAFAppHttpAPI>> pathMap = this.apiMapping.get(inputPath);
         if (pathMap != null) {
            Table<String, String, WAFAppHttpAPI> methodMap = pathMap.get(inputMethod);
            if (methodMap != null && !methodMap.isEmpty()) {
               if (opParamName != null && opParamValue != null) {
                  return (WAFAppHttpAPI)methodMap.get(opParamName, opParamValue);
               }

               if (opParamName == null && opParamValue == null) {
                  return (WAFAppHttpAPI)methodMap.get("__Z_WAF_ACTION_PARAM__", "__Z_WAF_ACTION_PARAM__");
               }
            }
         }

         return null;
      }
   }

   @Override
   public WAFAppAPI getAPI(Object key) throws APIException, APIValidationException {
      if (key instanceof HttpAPIDefinition) {
         HttpAPIDefinition apiDefinition = (HttpAPIDefinition)key;
         String inputPath = apiDefinition.getPath();
         String inputMethod = apiDefinition.getMethod();
         if (this.apiMapping != null) {
            Map<String, Table<String, String, WAFAppHttpAPI>> pathMap = this.get(inputPath, inputMethod);
            if (pathMap != null) {
               Table<String, String, WAFAppHttpAPI> methodMap = pathMap.get(inputMethod);
               if (methodMap != null && !methodMap.isEmpty()) {
                  for (String actionParam : methodMap.rowKeySet()) {
                     String[] actionParamValue = apiDefinition.getParsedParameterMap().get(actionParam);
                     if (actionParamValue != null && !actionParam.equals("__Z_WAF_ACTION_PARAM__")) {
                        if (actionParamValue.length > 1) {
                           LOGGER.log(Level.SEVERE, "Extra Action Param Values for path : {0}", inputPath);
                           throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_PARAMETER);
                        }

                        WAFAppAPI api = (WAFAppAPI)methodMap.get(actionParam, actionParamValue[0]);
                        if (api != null) {
                           apiDefinition.addValidatedParam(actionParam, actionParamValue[0]);
                           return api;
                        }
                     }
                  }

                  WAFAppAPI api = (WAFAppAPI)methodMap.get("__Z_WAF_ACTION_PARAM__", "__Z_WAF_ACTION_PARAM__");
                  if (api != null) {
                     return api;
                  }
               }
            }
         }
      }

      return null;
   }

   public Map<String, Table<String, String, WAFAppHttpAPI>> get(String key, String method) throws APIException {
      if (this.apiMapping == null) {
         return null;
      } else {
         Map<String, Table<String, String, WAFAppHttpAPI>> value = this.apiMapping.get(key);
         if (value == null) {
            value = this.getfromPathSegment(key, method);
            if (value == null) {
               value = this.getFromPattern(key);
            }
         }

         return value;
      }
   }

   private Map<String, Table<String, String, WAFAppHttpAPI>> getFromPattern(String key) {
      for (Entry<String, Pattern> entry : this.patternMapping.entrySet()) {
         if (entry.getValue().matcher(key).matches()) {
            return this.apiMapping.get(entry.getKey());
         }
      }

      return null;
   }

   private Map<String, Table<String, String, WAFAppHttpAPI>> getfromPathSegment(String key, String method) throws APIException {
      String normalisedKey = key;
      if (key.startsWith("/")) {
         normalisedKey = key.substring(1, key.length());
      }

      List<String> inputPathSegments = StringUtil.splitToList("/", normalisedKey);
      int size = inputPathSegments.size();
      String path = this.pathResourceConfiguration.getPath(normalisedKey, method);
      return path != null ? this.apiMapping.get(path) : null;
   }

   @Override
   public void handleAPINotFound(HttpAPIDefinition apiDefinition) throws APIException, APIValidationException {
      if (this.getWAFAgent().isApiDiscoveryEnabled()) {
         this.learn(apiDefinition);
      } else {
         throw new APIValidationException(APIValidationErrorCode.API_NOT_FOUND);
      }
   }

   public void learn(HttpAPIDefinition apiDefinition) throws APIException {
      try {
         APILearnResult apiLearnResult = this.pathResourceConfiguration.learn(apiDefinition);
         if (apiLearnResult != null) {
            String configMethod = apiLearnResult.getLearnMethod();
            if (apiLearnResult.getWrongPath() != null) {
               for (String wrongConfigPath : apiLearnResult.getWrongPath()) {
                  Map<String, Table<String, String, WAFAppHttpAPI>> methodMap = this.apiMapping.get(wrongConfigPath);
                  if (methodMap != null) {
                     for (Entry<String, Table<String, String, WAFAppHttpAPI>> methodMapEntry : methodMap.entrySet()) {
                        for (WAFAppHttpAPI apiToBeRemoved : methodMapEntry.getValue().values()) {
                           super.removeAPI(apiToBeRemoved);
                        }
                     }
                  }
               }
            }

            if (apiLearnResult.getLearnedAPIs() != null) {
               for (Entry<String, WAFAppHttpAPI> apiEntry : apiLearnResult.getLearnedAPIs().entrySet()) {
                  WAFAppHttpAPI appHttpApi = apiEntry.getValue();
                  WAFAppHttpAPI existingAPI = this.getAPI(appHttpApi);
                  if (existingAPI == null) {
                     this.addAPI(appHttpApi);
                  } else {
                     LOGGER.log(
                        Level.WARNING,
                        "App API: {0} with path: {1} and method: {2} already initialized, so duplicate API  is dicarded during learn",
                        new Object[]{appHttpApi.getName(), appHttpApi.getPath(), appHttpApi.getMethod()}
                     );
                  }
               }
            }
         }
      } catch (APIDiscoveryException var12) {
         LOGGER.log(Level.SEVERE, "API Discovery failed with exception", (Throwable)var12);
      }
   }
}

package com.zoho.waf.api.pathparam;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.http.WAFAppAPIPathParam;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.containers.Tuple;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class PathResourceConfiguration {
   private static final Logger LOGGER = Logger.getLogger(PathResourceConfiguration.class.getName());
   private static final String DELIMITER = "/";
   private static final String PATH_PARAM_BEGIN_SYMBOL = "${";
   static final String ID_SYMBOL = ":";
   private Map<String, SizeBasedPathParamEntry> pathParamResourceMap;
   private WAFAgentProxy agentProxy = null;

   public PathResourceConfiguration(WAFAgentProxy agentProxy) {
      this.agentProxy = agentProxy;
   }

   public boolean addPathParamResource(WAFAppHttpAPI api) throws APIDiscoveryException {
      String path = api.getPath();
      String method = api.getMethod();
      Map<String, WAFAppAPIPathParam> pathParamMap = api.getPathParamMap();
      if (this.pathParamResourceMap == null) {
         this.pathParamResourceMap = new ConcurrentHashMap<>();
      }

      SizeBasedPathParamEntry sizeBasedResourceMap = this.pathParamResourceMap.get(method);
      if (sizeBasedResourceMap == null) {
         sizeBasedResourceMap = new SizeBasedPathParamEntry();
         this.pathParamResourceMap.put(method, sizeBasedResourceMap);
      }

      PathResource pathResource = this.createPathResource(path, pathParamMap);
      return sizeBasedResourceMap.add(pathResource);
   }

   private PathResource createPathResource(String uri, Map<String, WAFAppAPIPathParam> pathParamMap) throws APIDiscoveryException {
      if (uri.startsWith("/")) {
         uri = uri.substring(1, uri.length());
      }

      if (uri.endsWith("/")) {
         uri = uri.substring(0, uri.length() - 1);
      }

      List<String> resources = StringUtil.splitToList("/", uri);
      Map<Integer, Object> resourceMap = new ConcurrentHashMap<>(0);
      List<Integer> pathParamIndexes = Collections.synchronizedList(new ArrayList<>(1));

      for (int i = 0; i < resources.size(); i++) {
         String resource = resources.get(i);
         boolean idSymbolPresent = false;
         if (resource.startsWith(":")) {
            idSymbolPresent = true;
            resource = resource.substring(":".length());
         }

         if (resource.startsWith("${")) {
            String pathParamName = resource.substring(2, resource.length() - 1);
            WAFAppAPIPathParam pathParam = pathParamMap.get(pathParamName);
            if (pathParam == null) {
               LOGGER.log(Level.SEVERE, "no pathParam exist for pathParamName : {0}", pathParamName);
               throw new APIDiscoveryException(APIDiscoveryException.APIDiscoveryErrorCode.NO_PATH_PARAM_FOUND);
            }

            Tuple<String, WAFAppAPIPathParam> resourceTuple = null;
            if (idSymbolPresent) {
               resourceTuple = new Tuple<>(":", pathParam);
            } else {
               resourceTuple = new Tuple<>(null, pathParam);
            }

            resourceMap.put(i, resourceTuple);
            pathParamIndexes.add(i);
         } else {
            resourceMap.put(i, resource);
         }
      }

      return new PathResource(resourceMap, pathParamIndexes, this.agentProxy);
   }

   private Map<Integer, String> createResourceMap(String uri) {
      if (uri.startsWith("/")) {
         uri = uri.substring(1, uri.length());
      }

      if (uri.endsWith("/")) {
         uri = uri.substring(0, uri.length() - 1);
      }

      List<String> resources = StringUtil.splitToList("/", uri);
      Map<Integer, String> resourceMap = new ConcurrentHashMap<>(0);

      for (int i = 0; i < resources.size(); i++) {
         String resource = resources.get(i);
         resourceMap.put(i, resource);
      }

      return resourceMap;
   }

   public String getPath(String uri, String method) {
      if (this.pathParamResourceMap == null) {
         return null;
      } else {
         SizeBasedPathParamEntry sizeBasePathResourceMap = this.pathParamResourceMap.get(method);
         if (sizeBasePathResourceMap == null) {
            return null;
         } else {
            Map<Integer, String> resourceMap = this.createResourceMap(uri);
            int resourceSize = resourceMap.size();
            PathParamLookupEntry pathParamLookupEntry = sizeBasePathResourceMap.get(resourceSize);
            if (pathParamLookupEntry == null) {
               return null;
            } else {
               for (int i = 0; i < resourceSize; i++) {
                  String entry = resourceMap.get(i);
                  PathParamLookupEntry childEntry = pathParamLookupEntry.get(entry);
                  if (childEntry == null) {
                     childEntry = pathParamLookupEntry.get("*Z*Z*");
                  }

                  if (childEntry == null) {
                     return null;
                  }

                  if (i < resourceSize - 1) {
                     pathParamLookupEntry = childEntry;
                  } else {
                     List<PathResource> pathResources = null;

                     for (PathResource pathResource : childEntry.getPathResources()) {
                        if (pathResource.validatePathParam(resourceMap)) {
                           return pathResource.getPath();
                        }
                     }
                  }
               }

               return null;
            }
         }
      }
   }

   public Pattern getIDRegex() {
      return this.agentProxy.getAPIDiscoveryIDRegex();
   }

   public APILearnResult learn(HttpAPIDefinition apiDefinition) throws APIDiscoveryException {
      String method = apiDefinition.getMethod();
      String inputUri = apiDefinition.getPath();
      APILearnResult learnResult = new APILearnResult();
      learnResult.setLearnMethod(method);
      Map<Integer, Object> inputResourceMap = this.createResourceMapForLearning(inputUri);
      int resourceSize = inputResourceMap.size();
      if (this.pathParamResourceMap == null) {
         this.pathParamResourceMap = new ConcurrentHashMap<>();
      }

      SizeBasedPathParamEntry sizeBasedLookupmap = this.pathParamResourceMap.get(method);
      if (sizeBasedLookupmap == null) {
         sizeBasedLookupmap = new SizeBasedPathParamEntry();
         this.pathParamResourceMap.put(method, sizeBasedLookupmap);
      }

      PathParamLookupEntry childLookupMap = sizeBasedLookupmap.get(resourceSize);
      if (childLookupMap == null) {
         this.createAndUpdateNewPathResource(inputUri, method, learnResult);
      } else {
         boolean isPreviousAMatch = false;
         boolean isPreviousAPathParam = false;
         PathParamLookupEntry tempLookupMap = null;
         List<PathResource> storedPathResources = null;

         for (int i = 0; i < resourceSize; i++) {
            if (i < resourceSize - 1) {
               Object key = inputResourceMap.get(i);
               if (key instanceof String) {
                  tempLookupMap = childLookupMap.get(key.toString());
               }

               if (tempLookupMap != null) {
                  isPreviousAMatch = true;
               } else {
                  tempLookupMap = childLookupMap.get("*Z*Z*");
                  if (tempLookupMap != null) {
                     isPreviousAPathParam = true;
                  } else {
                     isPreviousAPathParam = false;
                     if (!isPreviousAMatch
                        || isPreviousAPathParam
                        || this.agentProxy.getAPIDiscoveryFeatureList().contains(inputResourceMap.get(i))
                        || !this.agentProxy.getAPIDiscoveryResourceRegex().matcher(key.toString()).matches()) {
                        return this.createAndUpdateNewPathResource(inputUri, method, learnResult);
                     }

                     isPreviousAMatch = false;
                     tempLookupMap = new PathParamLookupEntry();

                     for (Entry<String, PathParamLookupEntry> childLookupEntry : childLookupMap.entrySet()) {
                        for (Entry<String, PathParamLookupEntry> grandChildLookupEntry : childLookupEntry.getValue().entrySet()) {
                           tempLookupMap.put(grandChildLookupEntry.getKey(), grandChildLookupEntry.getValue());
                        }
                     }
                  }
               }

               childLookupMap = tempLookupMap;
            } else {
               Object keyx = inputResourceMap.get(resourceSize - 1);
               String keyStr = null;
               if (keyx instanceof String) {
                  keyStr = keyx.toString();
               } else {
                  keyStr = "*Z*Z*";
               }

               tempLookupMap = childLookupMap.get(keyStr);
               if (tempLookupMap == null) {
                  if (isPreviousAMatch && !isPreviousAPathParam) {
                     return this.createAndUpdateNewPathResource(inputUri, method, learnResult);
                  }

                  if (tempLookupMap == null) {
                     if (storedPathResources == null) {
                        storedPathResources = Collections.synchronizedList(new ArrayList<>());
                     }

                     for (Entry<String, PathParamLookupEntry> childLookupMapEntry : childLookupMap.entrySet()) {
                        List<PathResource> pathResources = childLookupMapEntry.getValue().getPathResources();
                        if (pathResources != null) {
                           storedPathResources.addAll(pathResources);
                        }
                     }
                  }
               } else {
                  List<PathResource> pathResources = tempLookupMap.getPathResources();
                  if (pathResources != null) {
                     storedPathResources = pathResources.stream().collect(Collectors.toList());
                  }
               }
            }
         }

         if (storedPathResources == null) {
            return this.createAndUpdateNewPathResource(inputUri, method, learnResult);
         }

         boolean isLearned = false;

         for (PathResource storedPathResource : storedPathResources) {
            if (storedPathResource != null) {
               try {
                  PathResource pathResourceUnderLearn = (PathResource)storedPathResource.clone();
                  List<PathResource> generatedPathResource = pathResourceUnderLearn.learn(apiDefinition, inputResourceMap);
                  if (generatedPathResource != null) {
                     List<PathResource> validPathResources = this.filterPathResources(pathResourceUnderLearn, generatedPathResource);
                     if (validPathResources.contains(pathResourceUnderLearn)) {
                        validPathResources.remove(pathResourceUnderLearn);
                     } else {
                        this.removePathResource(method, pathResourceUnderLearn);
                        learnResult.addWrongAPIPaths(pathResourceUnderLearn.getPath());
                     }

                     for (PathResource validPathResource : validPathResources) {
                        this.pathResourceMerge(method, validPathResource, learnResult);
                        PathParamLookupEntry lookupMap = sizeBasedLookupmap.get(resourceSize);
                        if (!lookupMap.add(validPathResource)) {
                           WAFAppHttpAPI api = this.createNewAPI(method, validPathResource);
                           learnResult.addLearnedAPIs(api);
                           validPathResource.getLearnedRequest().removeLearnedValues();
                        }
                     }
                  } else {
                     String storedPathBeforeLearn = storedPathResource.getPath();
                     String storedPathAfterLearn = pathResourceUnderLearn.getPath();
                     if (!storedPathBeforeLearn.equals(storedPathAfterLearn)) {
                        this.removePathResource(method, storedPathResource);
                        WAFAppHttpAPI api = this.createNewAPI(method, pathResourceUnderLearn);
                        if (!this.addPathParamResource(api)) {
                           learnResult.addLearnedAPIs(api);
                           learnResult.addWrongAPIPaths(storedPathBeforeLearn);
                        }
                     } else {
                        storedPathResource.setLearnedRequest((LearnedRequest)pathResourceUnderLearn.getLearnedRequest().clone());
                     }
                  }

                  isLearned = true;
               } catch (CloneNotSupportedException var23) {
                  LOGGER.log(Level.SEVERE, "Path resource clone failed with excetion {0}", var23.getMessage());
                  throw new APIDiscoveryException(APIDiscoveryException.APIDiscoveryErrorCode.PATH_RESOURCE_CLONE_FAILED, var23);
               }
            }
         }

         if (!isLearned) {
            return this.createAndUpdateNewPathResource(inputUri, method, learnResult);
         }
      }

      return learnResult;
   }

   private void removePathResource(String method, PathResource wrongPathResource) {
      SizeBasedPathParamEntry map = this.pathParamResourceMap.get(method);
      map.removePathResource(wrongPathResource);
   }

   private WAFAppHttpAPI createNewAPI(String method, PathResource validPathResource) throws APIDiscoveryException {
      WAFAppHttpAPI api = new WAFAppHttpAPI(this.agentProxy.getWAFApp(), "", validPathResource.getPath(), method);
      api.setName();
      api.setPathParam(validPathResource.getPathParamMap());
      api.setActionParamName("__Z_WAF_ACTION_PARAM__");
      api.setActionParamValue("__Z_WAF_ACTION_PARAM__");
      api.setLastDiscoveredTime(System.currentTimeMillis());
      return api;
   }

   public APILearnResult createAndUpdateNewPathResource(String inputUri, String method, APILearnResult learnResult) throws APIDiscoveryException {
      PathResource newPathResource = this.createPathResourceForLearning(inputUri, null);
      WAFAppHttpAPI api = this.createNewAPI(method, newPathResource);
      if (!this.addPathParamResource(api)) {
         learnResult.addLearnedAPIs(api);
      }

      return learnResult;
   }

   private PathResource createPathResourceForLearning(String uri, Map<String, WAFAppAPIPathParam> pathParamMap) {
      Map<Integer, Object> resourceMap = this.createResourceMapForLearning(uri);
      List<Integer> pathParamIndexes = Collections.synchronizedList(new ArrayList<>(1));

      for (int i = 0; i < resourceMap.size(); i++) {
         if (resourceMap.get(i) instanceof Tuple) {
            pathParamIndexes.add(i);
         }
      }

      return new PathResource(resourceMap, pathParamIndexes, this.agentProxy);
   }

   private Map<Integer, Object> createResourceMapForLearning(String uri) {
      if (uri.startsWith("/")) {
         uri = uri.substring(1, uri.length());
      }

      if (uri.endsWith("/")) {
         uri = uri.substring(0, uri.length() - 1);
      }

      List<String> resources = StringUtil.splitToList("/", uri);
      Map<Integer, Object> resourceMap = new ConcurrentHashMap<>(0);

      for (int i = 0; i < resources.size(); i++) {
         String resource = resources.get(i);
         String temp = resource;
         boolean hasIDSymbol = false;
         if (resource.startsWith(":")) {
            hasIDSymbol = true;
            temp = resource.substring(":".length());
         }

         if (this.getIDRegex().matcher(temp).matches()) {
            WAFAppAPIPathParam newPathParam = new WAFAppAPIPathParam("pathParam_" + i, this.getIDRegex());
            Tuple<String, WAFAppAPIPathParam> resourceTuple = null;
            if (hasIDSymbol) {
               resourceTuple = new Tuple<>(":", newPathParam);
            } else {
               resourceTuple = new Tuple<>(null, newPathParam);
            }

            resourceMap.put(i, resourceTuple);
         } else {
            resourceMap.put(i, resource);
         }
      }

      return resourceMap;
   }

   private List<PathResource> filterPathResources(PathResource storedPathResource, List<PathResource> newPathResources) {
      int paramDiffCount = Integer.MAX_VALUE;
      List<PathResource> validPathResources = null;
      Map<String, Map> inpuResourceMap = new ConcurrentHashMap<>();

      for (PathResource newPathResource : newPathResources) {
         if (storedPathResource != newPathResource) {
            int totalRequestMatched = 0;

            for (HttpRequestDefinition request : storedPathResource.getLearnedRequest().getLearnedRequest()) {
               String uri = request.getURI();
               boolean ismatch = true;
               Map<Integer, String> inputResourceMap = inpuResourceMap.get(uri);
               if (inputResourceMap == null) {
                  inputResourceMap = this.createResourceMap(uri);
               }

               Map<Integer, Object> resourceMap = newPathResource.getResourceMap();

               for (int i = 0; i < inputResourceMap.size(); i++) {
                  Object resource = resourceMap.get(i);
                  if (resource instanceof String) {
                     if (!resource.equals(inputResourceMap.get(i))) {
                        ismatch = false;
                        break;
                     }
                  } else {
                     Tuple<String, WAFAppAPIPathParam> resourceTuple = (Tuple<String, WAFAppAPIPathParam>)resource;
                     String value = inputResourceMap.get(i);
                     if (!PathResource.validatePathParam(resourceTuple, value)) {
                        ismatch = false;
                        break;
                     }
                  }
               }

               if (ismatch) {
                  totalRequestMatched++;
               }
            }

            if (totalRequestMatched > 1) {
               int diffCount = newPathResource.getLearnedRequest().getParamDiffCount();
               if (paramDiffCount > diffCount) {
                  List<PathResource> validatedPathResource = Collections.synchronizedList(new ArrayList<>());
                  validatedPathResource.add(newPathResource);
                  validPathResources = validatedPathResource;
                  paramDiffCount = diffCount;
               } else if (paramDiffCount == diffCount) {
                  validPathResources.add(newPathResource);
               }
            }
         } else {
            validPathResources.add(newPathResource);
         }
      }

      int diffCount = storedPathResource.getLearnedRequest().getParamDiffCount();
      if (paramDiffCount > diffCount) {
         List<PathResource> validatedPathResource = Collections.synchronizedList(new ArrayList<>());
         validatedPathResource.add(storedPathResource);
         validPathResources = validatedPathResource;
      } else if (paramDiffCount == diffCount) {
         validPathResources.add(storedPathResource);
      }

      return validPathResources;
   }

   private void pathResourceMerge(String method, PathResource newPathResource, APILearnResult learnResult) {
      PathParamLookupEntry pathParamEntry = this.pathParamResourceMap.get(method).get(newPathResource.getResourceCount());
      Map<Integer, Object> newResourceMap = newPathResource.getResourceMap();
      this.pathResourceMerge(pathParamEntry, newResourceMap, 0, learnResult);
   }

   private boolean pathResourceMerge(PathParamLookupEntry pathParamEntry, Map<Integer, Object> newResourceMap, int currentIndex, APILearnResult learnResult) {
      if (currentIndex == newResourceMap.size()) {
         List<PathResource> storedPathResoures = pathParamEntry.getPathResources();
         List<PathResource> mergedPathResoures = Collections.synchronizedList(new ArrayList<>(storedPathResoures));

         for (PathResource storedPathResource : storedPathResoures) {
            if (this.compareResourceMap(newResourceMap, storedPathResource.getResourceMap())) {
               mergedPathResoures.remove(storedPathResource);
               learnResult.addWrongAPIPaths(storedPathResource.getPath());
            }
         }

         if (mergedPathResoures.size() == 0) {
            pathParamEntry.clear();
            return true;
         }

         pathParamEntry.addPathResources(mergedPathResoures);
      }

      Object newResource = newResourceMap.get(currentIndex);
      if (newResource instanceof String) {
         PathParamLookupEntry childEntry = pathParamEntry.get(newResource.toString());
         if (childEntry != null) {
            if (this.pathResourceMerge(childEntry, newResourceMap, ++currentIndex, learnResult)) {
               if (childEntry.isEmpty()) {
                  pathParamEntry.remove(newResource.toString());
               }

               return true;
            }
         }
      } else {
         Tuple<String, WAFAppAPIPathParam> newResourceTuple = (Tuple<String, WAFAppAPIPathParam>)newResource;

         for (Entry<String, PathParamLookupEntry> entry : pathParamEntry.entrySet()) {
            String entryKey = entry.getKey();
            if (!"*Z*Z*".equals(entryKey)) {
               PathParamLookupEntry entryValue = entry.getValue();
               if (PathResource.validatePathParam(newResourceTuple, entryKey)) {
                  if (this.pathResourceMerge(entryValue, newResourceMap, ++currentIndex, learnResult)) {
                     pathParamEntry.remove(newResource.toString());
                     return true;
                  }
               }
            }
         }
      }

      return false;
   }

   private boolean compareResourceMap(Map<Integer, Object> newResourceMap, Map<Integer, Object> storedResourceMap) {
      if (storedResourceMap != null && newResourceMap != null && storedResourceMap.size() == newResourceMap.size()) {
         boolean ismatch = true;

         for (int i = 0; i < storedResourceMap.size(); i++) {
            Object newResource = newResourceMap.get(i);
            if (newResource instanceof String) {
               if (!newResource.equals(storedResourceMap.get(i))) {
                  ismatch = false;
                  break;
               }
            } else {
               Tuple<String, WAFAppAPIPathParam> newResourceTuple = (Tuple<String, WAFAppAPIPathParam>)newResource;
               Object storedValue = storedResourceMap.get(i);
               if (storedValue instanceof String) {
                  String valueStr = (String)storedValue;
                  if (!PathResource.validatePathParam(newResourceTuple, valueStr)) {
                     ismatch = false;
                     break;
                  }
               } else {
                  Tuple<String, WAFAppAPIPathParam> valueTuple = (Tuple<String, WAFAppAPIPathParam>)storedValue;
                  if (valueTuple.t1() != null && newResourceTuple.t1() != null) {
                     if (!valueTuple.t1().equals(newResourceTuple.t1())) {
                        ismatch = false;
                     } else if (!valueTuple.t2().getNameRegexReference().equals(newResourceTuple.t2().getNameRegexReference())) {
                        ismatch = false;
                     }
                  }
               }
            }
         }

         return ismatch;
      } else {
         return false;
      }
   }
}
